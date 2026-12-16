package com.kakum.lodge.service;

import com.kakum.lodge.dto.BookingOutcome;
import com.kakum.lodge.dto.CabinBookingRequest;
import com.kakum.lodge.exception.IdempotencyKeyReusedException;
import com.kakum.lodge.model.Booking;
import com.kakum.lodge.model.BookingEvent;
import com.kakum.lodge.model.BookingIntent;
import com.kakum.lodge.model.Cabin;
import com.kakum.lodge.model.IdempotencyKey;
import com.kakum.lodge.model.IdempotencyRecord;
import com.kakum.lodge.model.PriceQuote;
import com.kakum.lodge.model.StayPeriod;
import com.kakum.lodge.repository.BookingRepository;
import com.kakum.lodge.repository.IdempotencyKeyRepository;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * Books cabins for guests so that a retried request never creates a second booking.
 *
 * <p>Two things prevent duplicates. A request carries an idempotency key: a retry with the same
 * key and the same request receives the original confirmation and changes nothing. Independently,
 * {@link BookingRules} refuses nights the cabin is already booked for, whatever the key.
 */
@Service
public class CabinBookingService {

    private final BookingRules rules;
    private final PricingPolicy pricing;
    private final BookingRepository bookings;
    private final IdempotencyKeyRepository idempotencyKeys;
    private final BookingHistoryService history;
    private final BookingResponseMapper mapper;
    private final BookingWriteLock writeLock;

    /** Creates the service; every collaborator is injected by Spring. */
    public CabinBookingService(BookingRules rules, PricingPolicy pricing,
            BookingRepository bookings, IdempotencyKeyRepository idempotencyKeys,
            BookingHistoryService history, BookingResponseMapper mapper,
            BookingWriteLock writeLock) {
        this.rules = rules;
        this.pricing = pricing;
        this.bookings = bookings;
        this.idempotencyKeys = idempotencyKeys;
        this.history = history;
        this.mapper = mapper;
        this.writeLock = writeLock;
    }

    /**
     * Books a cabin, or replays the original confirmation if this request was already handled.
     *
     * @param cabinId the cabin to book
     * @param idempotencyKey the client's key for this booking attempt
     * @param request the stay and guest details, already checked by Bean Validation
     * @return the confirmation, marked as replayed if an earlier request created it
     * @throws com.kakum.lodge.exception.InvalidIdempotencyKeyException if the key is missing,
     *     blank or too long
     * @throws IdempotencyKeyReusedException if the key was used for a different request
     * @throws com.kakum.lodge.exception.NotFoundException if the cabin does not exist
     * @throws com.kakum.lodge.exception.BookingRuleViolationException if the stay breaks a rule
     *     in {@link BookingRules}
     * @throws com.kakum.lodge.exception.CabinUnavailableException if any night is already booked
     */
    public BookingOutcome book(Long cabinId, String idempotencyKey, CabinBookingRequest request) {
        IdempotencyKey key = new IdempotencyKey(idempotencyKey);
        BookingIntent intent = toIntent(cabinId, request);
        return writeLock.call(() -> bookOrReplay(key, intent));
    }

    /**
     * Runs under the booking write lock, so "check the key and the dates, then save" is one step:
     * two copies of a request arriving together cannot both pass the checks before either saves.
     */
    private BookingOutcome bookOrReplay(IdempotencyKey key, BookingIntent intent) {
        Optional<IdempotencyRecord> earlier = idempotencyKeys.findByKey(key);
        if (earlier.isPresent()) {
            return replay(earlier.get(), intent);
        }
        return BookingOutcome.created(mapper.toConfirmation(createBooking(key, intent)));
    }

    private BookingOutcome replay(IdempotencyRecord earlier, BookingIntent intent) {
        if (!earlier.intent().equals(intent)) {
            throw new IdempotencyKeyReusedException();
        }
        BookingEvent created = history.findCreated(earlier.bookingId())
                .orElseThrow(() -> new IllegalStateException(
                        "Booking " + earlier.bookingId() + " has a key but no creation event"));
        return BookingOutcome.replayed(mapper.toConfirmation(created));
    }

    private BookingEvent createBooking(IdempotencyKey key, BookingIntent intent) {
        Cabin cabin = rules.cabinToBook(intent);
        PriceQuote price = pricing.quote(cabin, intent.stay());
        Booking saved = bookings.save(intent.toBooking());
        BookingEvent created = history.recordGuestBooking(saved, price, key);
        idempotencyKeys.save(new IdempotencyRecord(key, intent, saved.getId()));
        return created;
    }

    private BookingIntent toIntent(Long cabinId, CabinBookingRequest request) {
        return new BookingIntent(cabinId, new StayPeriod(request.checkIn(), request.checkOut()),
                request.guests(), request.guestName(), request.phone());
    }
}
