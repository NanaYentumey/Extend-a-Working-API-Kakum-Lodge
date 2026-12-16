package com.kakum.lodge;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.kakum.lodge.dto.BookingOutcome;
import com.kakum.lodge.dto.CabinBookingRequest;
import com.kakum.lodge.exception.CabinUnavailableException;
import com.kakum.lodge.repository.BookingRepository;
import com.kakum.lodge.service.CabinBookingService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;

/**
 * Sends several copies of a booking at the same moment, as a client that times out and retries
 * while its first request is still running would.
 */
@SpringBootTest
@Import(FixedClockConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CabinBookingConcurrencyTest {

    private static final int COPIES = 8;

    /** Cabin 1 starts with one seeded booking (27 to 29 December). */
    private static final int SEEDED_CABIN_1_BOOKINGS = 1;

    private static final CabinBookingRequest REQUEST = new CabinBookingRequest(
            LocalDate.parse("2027-01-08"), LocalDate.parse("2027-01-11"), 2, "Ama Mensah",
            "0241234567");

    @Autowired
    private CabinBookingService service;

    @Autowired
    private BookingRepository bookings;

    @Test
    void identicalRequestsArrivingTogetherCreateOneBooking() throws Exception {
        List<Outcome> outcomes = sendTogether(copy -> () -> service.book(1L, "same-key", REQUEST));

        assertEquals(SEEDED_CABIN_1_BOOKINGS + 1, bookings.findByCabinId(1L).size());
        assertEquals(1, outcomes.stream().filter(Outcome::created).count());
        assertEquals(1, outcomes.stream().map(Outcome::bookingId).distinct().count());
    }

    @Test
    void differentKeysForTheSameNightsArrivingTogetherBookThemOnce() throws Exception {
        List<Outcome> outcomes = sendTogether(
                copy -> () -> service.book(1L, "key-" + copy, REQUEST));

        assertEquals(SEEDED_CABIN_1_BOOKINGS + 1, bookings.findByCabinId(1L).size());
        assertEquals(1, outcomes.stream().filter(Outcome::created).count());
        assertEquals(COPIES - 1, outcomes.stream().filter(Outcome::conflicted).count());
    }

    /** Starts every copy, releases them at once and waits for all of them. */
    private static List<Outcome> sendTogether(IntFunction<Callable<BookingOutcome>> copies)
            throws InterruptedException {
        CountDownLatch start = new CountDownLatch(1);
        List<Future<BookingOutcome>> futures = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(COPIES)) {
            for (int copy = 0; copy < COPIES; copy++) {
                Callable<BookingOutcome> call = copies.apply(copy);
                futures.add(executor.submit(() -> {
                    start.await();
                    return call.call();
                }));
            }
            start.countDown();
        }
        List<Outcome> outcomes = new ArrayList<>();
        for (Future<BookingOutcome> future : futures) {
            outcomes.add(Outcome.of(future));
        }
        return outcomes;
    }

    /** What one copy of the request got back. */
    private record Outcome(Long bookingId, boolean created, boolean conflicted) {

        static Outcome of(Future<BookingOutcome> future) throws InterruptedException {
            try {
                BookingOutcome outcome = future.get();
                return new Outcome(outcome.booking().id(), !outcome.replayed(), false);
            } catch (ExecutionException e) {
                if (e.getCause() instanceof CabinUnavailableException) {
                    return new Outcome(null, false, true);
                }
                throw new AssertionError("Unexpected failure booking a cabin", e.getCause());
            }
        }
    }
}
