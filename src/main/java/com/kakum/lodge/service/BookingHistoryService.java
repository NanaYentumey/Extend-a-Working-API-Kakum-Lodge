package com.kakum.lodge.service;

import com.kakum.lodge.dto.BookingHistoryEntryResponse;
import com.kakum.lodge.dto.NightlyChargeResponse;
import com.kakum.lodge.dto.PriceResponse;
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

    private final BookingHistoryRepository history;
    private final BookingRepository bookings;
    private final CabinRepository cabins;
    private final PricingPolicy pricing;
    private final Clock clock;

    public BookingHistoryService(BookingHistoryRepository history, BookingRepository bookings,
                                 CabinRepository cabins, PricingPolicy pricing, Clock clock) {
        this.history = history;
        this.bookings = bookings;
        this.cabins = cabins;
        this.pricing = pricing;
        this.clock = clock;
    }

    /** Records a booking made at the front desk, priced as of now. */
    public void recordCreated(Booking booking) {
        history.append(BookingEvent.created(booking, quoteFor(booking), clock.instant()));
    }

    /**
     * Records a booking a guest made, with the price they were quoted and the key they used.
     *
     * @return the recorded event, from which the confirmation is built and later replayed
     */
    public BookingEvent recordGuestBooking(Booking booking, PriceQuote price, IdempotencyKey key) {
        BookingEvent event = BookingEvent.guestBooked(booking, price, clock.instant(), key);
        history.append(event);
        return event;
    }

    /** Returns the event that recorded a booking's creation, if it was recorded. */
    public Optional<BookingEvent> findCreated(Long bookingId) {
        return history.findByBookingId(bookingId).stream()
                .filter(event -> event.type() == BookingEventType.CREATED)
                .findFirst();
    }

    /**
     * Records a front-desk change. The agreed price is kept unless the cabin or dates changed.
     *
     * @param before the booking before the change
     * @param after the booking after the change
     */
    public void recordChanged(Booking before, Booking after) {
        PriceQuote price = isSameStay(before, after) ? agreedPrice(before) : quoteFor(after);
        history.append(BookingEvent.changed(after, price, clock.instant()));
    }

    /** Records a front-desk deletion with the booking's last state and agreed price. */
    public void recordDeleted(Booking booking) {
        history.append(BookingEvent.deleted(booking, agreedPrice(booking), clock.instant()));
    }

    /**
     * Records a guest's cancellation with the booking's last state and agreed price.
     *
     * @return the recorded event, from which the cancellation is read back
     */
    public BookingEvent recordCancelled(Booking booking, String reason) {
        BookingEvent event = BookingEvent.cancelled(booking, agreedPrice(booking),
                clock.instant(), reason);
        history.append(event);
        return event;
    }

    /** Returns the event that recorded a booking's cancellation, if it was cancelled. */
    public Optional<BookingEvent> findCancellation(Long bookingId) {
        return history.findByBookingId(bookingId).stream()
                .filter(event -> event.type() == BookingEventType.CANCELLED)
                .findFirst();
    }

    /**
     * Returns a booking's history, oldest first.
     *
     * @throws NotFoundException if the booking is neither active nor in the history
     */
    public List<BookingHistoryEntryResponse> historyOf(Long bookingId) {
        List<BookingEvent> events = history.findByBookingId(bookingId);
        if (events.isEmpty() && bookings.findById(bookingId).isEmpty()) {
            throw new NotFoundException("Booking " + bookingId + " not found");
        }
        return events.stream().map(BookingHistoryService::toResponse).toList();
    }

    private PriceQuote agreedPrice(Booking booking) {
        return history.findLatest(booking.getId())
                .map(BookingEvent::price)
                .orElseGet(() -> quoteFor(booking));
    }

    private PriceQuote quoteFor(Booking booking) {
        if (StayPeriod.of(booking).nights() > LONGEST_PRICED_STAY_NIGHTS) {
            return null;
        }
        return cabins.findById(booking.getCabinId())
                .map(cabin -> pricing.quote(cabin, StayPeriod.of(booking)))
                .orElse(null);
    }

    private static boolean isSameStay(Booking before, Booking after) {
        return before.getCabinId().equals(after.getCabinId())
                && StayPeriod.of(before).equals(StayPeriod.of(after));
    }

    static BookingHistoryEntryResponse toResponse(BookingEvent event) {
        return new BookingHistoryEntryResponse(event.type().name(), event.occurredAt(),
                BookingService.toResponse(event.booking()), toResponse(event.price()),
                event.idempotencyKey(), event.reason());
    }

    static PriceResponse toResponse(PriceQuote price) {
        if (price == null) {
            return null;
        }
        List<NightlyChargeResponse> charges = price.nightlyCharges().stream()
                .map(charge -> new NightlyChargeResponse(charge.date(), charge.rate()))
                .toList();
        return new PriceResponse(charges, price.total());
    }
}
