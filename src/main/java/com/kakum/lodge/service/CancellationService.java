package com.kakum.lodge.service;

import com.kakum.lodge.dto.CancellationOutcome;
import com.kakum.lodge.dto.CancellationRequest;
import com.kakum.lodge.dto.CancellationResponse;
import com.kakum.lodge.exception.BookingStateConflictException;
import com.kakum.lodge.exception.NotFoundException;
import com.kakum.lodge.model.Booking;
import com.kakum.lodge.model.BookingEvent;
import com.kakum.lodge.repository.BookingRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * Lets guests cancel their own bookings before their stay starts, without losing the record.
 *
 * <p>A cancelled booking leaves the active list, so its nights can be booked again and the front
 * desk no longer sees it; the cancellation, its reason and the agreed price stay in the history.
 * Repeating the same cancellation changes nothing, so a retry over a bad connection is harmless.
 */
@Service
public class CancellationService {

    private final BookingRepository bookings;
    private final BookingHistoryService history;
    private final Clock clock;
    private final BookingResponseMapper mapper;
    private final BookingWriteLock writeLock;

    public CancellationService(BookingRepository bookings, BookingHistoryService history,
            Clock clock, BookingResponseMapper mapper, BookingWriteLock writeLock) {
        this.bookings = bookings;
        this.history = history;
        this.clock = clock;
        this.mapper = mapper;
        this.writeLock = writeLock;
    }

    /**
     * Cancels a booking, or returns the existing cancellation if this request was already applied.
     *
     * @throws NotFoundException if there is no active or cancelled booking with this id
     * @throws BookingStateConflictException if the stay has started, or the booking was already
     *     cancelled for a different reason
     */
    public CancellationOutcome cancel(Long bookingId, CancellationRequest request) {
        return writeLock.call(() -> cancelOrRepeat(bookingId, request));
    }

    /**
     * Runs under the booking write lock, so "check the booking, then cancel it" is one step: a
     * retry cannot cancel twice, and a front-desk change cannot save the booking back.
     */
    private CancellationOutcome cancelOrRepeat(Long bookingId, CancellationRequest request) {
        Optional<BookingEvent> earlier = history.findCancellation(bookingId);
        if (earlier.isPresent()) {
            return repeat(earlier.get(), request);
        }
        Booking booking = bookings.findById(bookingId)
                .orElseThrow(() -> bookingNotFound(bookingId));
        checkNotStarted(booking);
        bookings.deleteById(bookingId);
        BookingEvent cancelled = history.recordCancelled(booking, request.reason());
        return CancellationOutcome.cancelled(mapper.toCancellation(cancelled));
    }

    /**
     * Returns a booking's cancellation.
     *
     * @throws NotFoundException if the booking has not been cancelled
     */
    public CancellationResponse get(Long bookingId) {
        return history.findCancellation(bookingId)
                .map(mapper::toCancellation)
                .orElseThrow(() -> new NotFoundException(
                        "Booking " + bookingId + " has not been cancelled"));
    }

    private CancellationOutcome repeat(BookingEvent earlier, CancellationRequest request) {
        if (!earlier.reason().equals(request.reason())) {
            throw new BookingStateConflictException("Booking " + earlier.bookingId()
                    + " was already cancelled for a different reason");
        }
        return CancellationOutcome.repeated(mapper.toCancellation(earlier));
    }

    private void checkNotStarted(Booking booking) {
        if (!LocalDate.now(clock).isBefore(booking.getCheckIn())) {
            throw new BookingStateConflictException("Booking " + booking.getId()
                    + " can no longer be cancelled: the stay started on " + booking.getCheckIn());
        }
    }

    private NotFoundException bookingNotFound(Long bookingId) {
        return new NotFoundException("Booking " + bookingId + " not found");
    }
}
