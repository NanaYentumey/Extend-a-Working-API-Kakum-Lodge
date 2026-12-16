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
import java.util.concurrent.locks.ReentrantLock;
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

    /** Makes "check the booking, then cancel it" one step, so a retry cannot cancel twice. */
    private final ReentrantLock cancellationLock = new ReentrantLock();

    public CancellationService(BookingRepository bookings, BookingHistoryService history,
                               Clock clock) {
        this.bookings = bookings;
        this.history = history;
        this.clock = clock;
    }

    /**
     * Cancels a booking, or returns the existing cancellation if this request was already applied.
     *
     * @throws NotFoundException if there is no active or cancelled booking with this id
     * @throws BookingStateConflictException if the stay has started, or the booking was already
     *     cancelled for a different reason
     */
    public CancellationOutcome cancel(Long bookingId, CancellationRequest request) {
        cancellationLock.lock();
        try {
            Optional<BookingEvent> earlier = history.findCancellation(bookingId);
            if (earlier.isPresent()) {
                return repeat(earlier.get(), request);
            }
            Booking booking = bookings.findById(bookingId)
                    .orElseThrow(() -> bookingNotFound(bookingId));
            checkNotStarted(booking);
            bookings.deleteById(bookingId);
            BookingEvent cancelled = history.recordCancelled(booking, request.reason());
            return new CancellationOutcome(toResponse(cancelled), true);
        } finally {
            cancellationLock.unlock();
        }
    }

    /**
     * Returns a booking's cancellation.
     *
     * @throws NotFoundException if the booking has not been cancelled
     */
    public CancellationResponse get(Long bookingId) {
        return history.findCancellation(bookingId)
                .map(CancellationService::toResponse)
                .orElseThrow(() -> new NotFoundException(
                        "Booking " + bookingId + " has not been cancelled"));
    }

    private static CancellationOutcome repeat(BookingEvent earlier, CancellationRequest request) {
        if (!earlier.reason().equals(request.reason())) {
            throw new BookingStateConflictException("Booking " + earlier.bookingId()
                    + " was already cancelled for a different reason");
        }
        return new CancellationOutcome(toResponse(earlier), false);
    }

    private void checkNotStarted(Booking booking) {
        if (!LocalDate.now(clock).isBefore(booking.getCheckIn())) {
            throw new BookingStateConflictException("Booking " + booking.getId()
                    + " can no longer be cancelled: the stay started on " + booking.getCheckIn());
        }
    }

    private static NotFoundException bookingNotFound(Long bookingId) {
        return new NotFoundException("Booking " + bookingId + " not found");
    }

    private static CancellationResponse toResponse(BookingEvent cancelled) {
        return new CancellationResponse(cancelled.bookingId(), cancelled.reason(),
                cancelled.occurredAt());
    }
}
