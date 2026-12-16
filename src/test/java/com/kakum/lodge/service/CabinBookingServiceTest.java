package com.kakum.lodge.service;

import static org.junit.jupiter.api.Assertions.assertThrows;

import com.kakum.lodge.dto.CabinBookingRequest;
import com.kakum.lodge.model.BookingIntent;
import com.kakum.lodge.model.IdempotencyKey;
import com.kakum.lodge.model.IdempotencyRecord;
import com.kakum.lodge.model.StayPeriod;
import com.kakum.lodge.repository.BookingHistoryRepository;
import com.kakum.lodge.repository.BookingRepository;
import com.kakum.lodge.repository.CabinRepository;
import com.kakum.lodge.repository.IdempotencyKeyRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/**
 * Checks the invariant the replay relies on. A key is stored in the same locked step that records
 * its booking's creation, so a key without that event means the stores are corrupt; the service
 * must fail loudly rather than replay a confirmation it cannot rebuild.
 */
class CabinBookingServiceTest {

    private static final CabinBookingRequest REQUEST = new CabinBookingRequest(
            LocalDate.parse("2027-01-08"), LocalDate.parse("2027-01-11"), 2, "Ama Mensah",
            "0241234567");

    @Test
    void failsLoudlyWhenAKeyHasNoCreationEvent() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-10T09:00:00Z"), ZoneOffset.UTC);
        CabinRepository cabins = new CabinRepository();
        BookingRepository bookings = new BookingRepository();
        IdempotencyKeyRepository keys = new IdempotencyKeyRepository();
        BookingResponseMapper mapper = new BookingResponseMapper();
        PricingPolicy pricing = new FlatNightlyRatePricing();
        BookingHistoryService history = new BookingHistoryService(new BookingHistoryRepository(),
                bookings, cabins, pricing, clock, mapper);
        CabinBookingService service = new CabinBookingService(
                new BookingRules(cabins, bookings, clock), pricing, bookings, keys, history,
                mapper, new BookingWriteLock());
        BookingIntent intent = new BookingIntent(1L,
                new StayPeriod(REQUEST.checkIn(), REQUEST.checkOut()), REQUEST.guests(),
                REQUEST.guestName(), REQUEST.phone());
        keys.save(new IdempotencyRecord(new IdempotencyKey("k-1"), intent, 99L));

        assertThrows(IllegalStateException.class, () -> service.book(1L, "k-1", REQUEST));
    }
}
