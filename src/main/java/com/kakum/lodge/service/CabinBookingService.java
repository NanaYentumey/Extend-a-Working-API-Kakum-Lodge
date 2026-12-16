package com.kakum.lodge.service;

import com.kakum.lodge.dto.BookingConfirmationResponse;
import com.kakum.lodge.dto.BookingOutcome;
import com.kakum.lodge.dto.CabinBookingRequest;
import com.kakum.lodge.exception.BookingRuleViolationException;
import com.kakum.lodge.exception.CabinUnavailableException;
import com.kakum.lodge.exception.IdempotencyKeyReusedException;
import com.kakum.lodge.exception.NotFoundException;
import com.kakum.lodge.model.Booking;
import com.kakum.lodge.model.BookingEvent;
import com.kakum.lodge.model.BookingIntent;
import com.kakum.lodge.model.Cabin;
import com.kakum.lodge.model.IdempotencyKey;
import com.kakum.lodge.model.IdempotencyRecord;
import com.kakum.lodge.model.PriceQuote;
import com.kakum.lodge.model.StayPeriod;
import com.kakum.lodge.repository.BookingRepository;
import com.kakum.lodge.repository.CabinRepository;
import com.kakum.lodge.repository.IdempotencyKeyRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.stereotype.Service;

/**
 * Books cabins for guests so that a retried request never creates a second booking.
 *
 * <p>Two things prevent duplicates. A request carries an idempotency key: a retry with the same
 * key and the same request receives the original confirmation and changes nothing. Independently,
 * no booking is created for nights the cabin is already booked, whatever the key.
 */
@Service
public class CabinBookingService {

    /**
     * The longest stay a guest can book. Longer stays are arranged with the front desk; the limit
     * also keeps every quote, response and history event a bounded size.
     */
    public static final int MAX_NIGHTS = 30;

    private final CabinRepository cabins;
    private final BookingRepository bookings;
    private final IdempotencyKeyRepository idempotencyKeys;
    private final BookingHistoryService history;
    private final PricingPolicy pricing;
    private final Clock clock;

    /**
     * Makes "check the key and the dates, then save" one step. Without it, two copies of a request
     * arriving together could both pass the checks before either saves.
     */
    private final ReentrantLock bookingLock = new ReentrantLock();

    public CabinBookingService(CabinRepository cabins, BookingRepository bookings,
                               IdempotencyKeyRepository idempotencyKeys,
                               BookingHistoryService history, PricingPolicy pricing,
                               Clock clock) {
        this.cabins = cabins;
        this.bookings = bookings;
        this.idempotencyKeys = idempotencyKeys;
        this.history = history;
        this.pricing = pricing;
        this.clock = clock;
    }

    /**
     * Books a cabin, or replays the original confirmation if this request was already handled.
     *
     * @param cabinId the cabin to book
     * @param idempotencyKey the client's key for this booking attempt
     * @param request the stay and guest details, already checked by Bean Validation
     * @return the confirmation, marked as replayed if an earlier request created it
     * @throws com.kakum.lodge.exception.InvalidIdempotencyKeyException if the key is missing
     * @throws IdempotencyKeyReusedException if the key was used for a different request
     * @throws NotFoundException if the cabin does not exist
     * @throws BookingRuleViolationException if the stay starts in the past or has too many guests
     * @throws CabinUnavailableException if any night is already booked
     */
    public BookingOutcome book(Long cabinId, String idempotencyKey, CabinBookingRequest request) {
        IdempotencyKey key = new IdempotencyKey(idempotencyKey);
        BookingIntent intent = toIntent(cabinId, request);
        bookingLock.lock();
        try {
            Optional<IdempotencyRecord> earlier = idempotencyKeys.findByKey(key);
            if (earlier.isPresent()) {
                return replay(earlier.get(), intent);
            }
            return BookingOutcome.created(createBooking(key, intent));
        } finally {
            bookingLock.unlock();
        }
    }

    private BookingOutcome replay(IdempotencyRecord earlier, BookingIntent intent) {
        if (!earlier.intent().equals(intent)) {
            throw new IdempotencyKeyReusedException();
        }
        BookingEvent created = history.findCreated(earlier.bookingId())
                .orElseThrow(() -> new IllegalStateException(
                        "Booking " + earlier.bookingId() + " has a key but no creation event"));
        return BookingOutcome.replayed(toConfirmation(created));
    }

    private BookingConfirmationResponse createBooking(IdempotencyKey key, BookingIntent intent) {
        Long cabinId = intent.cabinId();
        Cabin cabin = cabins.findById(cabinId)
                .orElseThrow(() -> new NotFoundException("Cabin " + cabinId + " not found"));
        checkBookable(cabin, intent);
        PriceQuote price = pricing.quote(cabin, intent.stay());
        Booking saved = bookings.save(intent.toBooking());
        BookingEvent created = history.recordGuestBooking(saved, price, key);
        idempotencyKeys.save(new IdempotencyRecord(key, intent, saved.getId()));
        return toConfirmation(created);
    }

    private void checkBookable(Cabin cabin, BookingIntent intent) {
        if (intent.stay().checkIn().isBefore(LocalDate.now(clock))) {
            throw new BookingRuleViolationException("checkIn", "must be today or later");
        }
        if (intent.stay().nights() > MAX_NIGHTS) {
            throw new BookingRuleViolationException("checkOut",
                    "a stay can be at most " + MAX_NIGHTS + " nights");
        }
        if (intent.guests() > cabin.getSleeps()) {
            throw new BookingRuleViolationException("guests",
                    "Cabin " + cabin.getId() + " sleeps at most " + cabin.getSleeps());
        }
        bookings.findByCabinId(cabin.getId()).stream()
                .map(StayPeriod::of)
                .filter(intent.stay()::overlaps)
                .findFirst()
                .ifPresent(booked -> {
                    throw new CabinUnavailableException(cabin.getId(), booked.checkIn(),
                            booked.checkOut());
                });
    }

    private static BookingIntent toIntent(Long cabinId, CabinBookingRequest request) {
        return new BookingIntent(cabinId, new StayPeriod(request.checkIn(), request.checkOut()),
                request.guests(), request.guestName(), request.phone());
    }

    private static BookingConfirmationResponse toConfirmation(BookingEvent created) {
        Booking booking = created.booking();
        return new BookingConfirmationResponse(booking.getId(), booking.getCabinId(),
                booking.getCheckIn(), booking.getCheckOut(), StayPeriod.of(booking).nights(),
                booking.getGuests(), booking.getGuestName(), booking.getPhone(),
                BookingHistoryService.toResponse(created.price()), created.occurredAt());
    }
}
