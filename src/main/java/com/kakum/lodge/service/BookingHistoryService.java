package com.kakum.lodge.service;

import com.kakum.lodge.dto.BookingHistoryEntryResponse;
import com.kakum.lodge.exception.NotFoundException;
import com.kakum.lodge.model.Booking;
import com.kakum.lodge.model.BookingEvent;
import com.kakum.lodge.model.BookingEventType;
import com.kakum.lodge.model.IdempotencyKey;
import com.kakum.lodge.model.PriceQuote;
import com.kakum.lodge.model.StayPeriod;
import com.kakum.lodge.repository.BookingHistoryRepository;
import com.kakum.lodge.repository.BookingRepository;
import com.kakum.lodge.repository.CabinRepository;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * Keeps the history of every booking, so a disputed stay can always be reconstructed.
 *
 * <p>Each event stores the price that applied. Once seasonal pricing changes rates, a booking
 * still shows the price it was given, and changing a guest's details does not reprice it.
 */
@Service
public class BookingHistoryService {

    /**
     * Front-desk bookings have no length limit, but a quote holds one charge per night. Stays
     * longer than this are recorded without a price, so one booking cannot fill memory.
     */
    static final int LONGEST_PRICED_STAY_NIGHTS = 366;

    private final BookingHistoryRepository events;
    private final BookingRepository bookings;
    private final CabinRepository cabins;
    private final PricingPolicy pricing;
    private final Clock clock;
    private final BookingResponseMapper mapper;

    /** Creates the service; every collaborator is injected by Spring. */
    public BookingHistoryService(BookingHistoryRepository events, BookingRepository bookings,
            CabinRepository cabins, PricingPolicy pricing, Clock clock,
            BookingResponseMapper mapper) {
        this.events = events;
        this.bookings = bookings;
        this.cabins = cabins;
        this.pricing = pricing;
        this.clock = clock;
        this.mapper = mapper;
    }

    /** Records a booking made at the front desk, priced as of now. */
    public void recordCreated(Booking booking) {
        events.append(BookingEvent.created(booking, quoteFor(booking), clock.instant()));
    }

    /**
     * Records a booking a guest made, with the price they were quoted and the key they used.
     *
     * @return the recorded event, from which the confirmation is built and later replayed
     */
    public BookingEvent recordGuestBooking(Booking booking, PriceQuote price, IdempotencyKey key) {
        BookingEvent event = BookingEvent.guestBooked(booking, price, clock.instant(), key);
        events.append(event);
        return event;
    }

    /**
     * Records a front-desk change. The agreed price is kept unless the cabin or dates changed.
     *
     * @param before the booking before the change
     * @param after the booking after the change
     */
    public void recordChanged(Booking before, Booking after) {
        PriceQuote price = isSameStay(before, after) ? agreedPrice(before) : quoteFor(after);
        events.append(BookingEvent.changed(after, price, clock.instant()));
    }

    /** Records a front-desk deletion with the booking's last state and agreed price. */
    public void recordDeleted(Booking booking) {
        events.append(BookingEvent.deleted(booking, agreedPrice(booking), clock.instant()));
    }

    /**
     * Records a guest's cancellation with the booking's last state and agreed price.
     *
     * @return the recorded event, from which the cancellation is read back
     */
    public BookingEvent recordCancelled(Booking booking, String reason) {
        BookingEvent event = BookingEvent.cancelled(booking, agreedPrice(booking),
                clock.instant(), reason);
        events.append(event);
        return event;
    }

    /** Returns the event that recorded a booking's creation, if it was recorded. */
    public Optional<BookingEvent> findCreated(Long bookingId) {
        return findFirst(bookingId, BookingEventType.CREATED);
    }

    /** Returns the event that recorded a booking's cancellation, if it was cancelled. */
    public Optional<BookingEvent> findCancellation(Long bookingId) {
        return findFirst(bookingId, BookingEventType.CANCELLED);
    }

    /**
     * Returns a booking's history, oldest first.
     *
     * @throws NotFoundException if the booking is neither active nor in the history
     */
    public List<BookingHistoryEntryResponse> historyOf(Long bookingId) {
        List<BookingEvent> recorded = events.findByBookingId(bookingId);
        if (recorded.isEmpty() && bookings.findById(bookingId).isEmpty()) {
            throw NotFoundException.booking(bookingId);
        }
        return recorded.stream().map(mapper::toHistoryEntry).toList();
    }

    private Optional<BookingEvent> findFirst(Long bookingId, BookingEventType type) {
        return events.findByBookingId(bookingId).stream()
                .filter(event -> event.type() == type)
                .findFirst();
    }

    private PriceQuote agreedPrice(Booking booking) {
        return events.findLatest(booking.getId())
                .map(BookingEvent::price)
                .orElseGet(() -> quoteFor(booking));
    }

    private PriceQuote quoteFor(Booking booking) {
        StayPeriod stay = StayPeriod.of(booking);
        if (stay.nights() > LONGEST_PRICED_STAY_NIGHTS) {
            return null;
        }
        return cabins.findById(booking.getCabinId())
                .map(cabin -> pricing.quote(cabin, stay))
                .orElse(null);
    }

    private boolean isSameStay(Booking before, Booking after) {
        return before.getCabinId().equals(after.getCabinId())
                && StayPeriod.of(before).equals(StayPeriod.of(after));
    }
}
