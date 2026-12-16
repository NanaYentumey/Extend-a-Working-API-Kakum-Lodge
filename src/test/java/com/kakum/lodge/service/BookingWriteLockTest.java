package com.kakum.lodge.service;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kakum.lodge.dto.BookingRequest;
import com.kakum.lodge.dto.CancellationRequest;
import com.kakum.lodge.model.Booking;
import com.kakum.lodge.repository.BookingHistoryRepository;
import com.kakum.lodge.repository.BookingRepository;
import com.kakum.lodge.repository.CabinRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/**
 * Forces the one interleaving that could bring a cancelled booking back: a front-desk change has
 * read the booking and is about to save it when a guest cancels. The repository below holds that
 * save open, so the test does not depend on lucky timing.
 */
class BookingWriteLockTest {

    private static final Clock DECEMBER_10 =
            Clock.fixed(Instant.parse("2026-12-10T09:00:00Z"), ZoneOffset.UTC);

    @Test
    void aFrontDeskChangeCannotSaveBackABookingAGuestCancelledMeanwhile() throws Exception {
        HoldingBookingRepository bookings = new HoldingBookingRepository();
        CabinRepository cabins = new CabinRepository();
        BookingResponseMapper mapper = new BookingResponseMapper();
        BookingWriteLock writeLock = new BookingWriteLock();
        BookingHistoryService history = new BookingHistoryService(new BookingHistoryRepository(),
                bookings, cabins, new FlatNightlyRatePricing(), DECEMBER_10, mapper);
        BookingService frontDesk = new BookingService(bookings, cabins, history, mapper,
                writeLock);
        CancellationService cancellations = new CancellationService(bookings, history,
                DECEMBER_10, mapper, writeLock);
        Long id = frontDesk.create(request("Kofi Boateng")).id();

        bookings.holdNextSave();
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<?> change = executor.submit(() -> frontDesk.update(id, request("Kofi Owusu")));
            bookings.awaitHeldSave();
            Future<?> cancel = executor.submit(
                    () -> cancellations.cancel(id, new CancellationRequest("Change of plans")));
            change.get();
            cancel.get();
        }

        assertTrue(history.findCancellation(id).isPresent(), "the guest's cancellation applies");
        assertTrue(bookings.findById(id).isEmpty(), "the cancelled booking stays inactive");
    }

    private static BookingRequest request(String guestName) {
        return new BookingRequest(3L, LocalDate.parse("2027-03-01"),
                LocalDate.parse("2027-03-04"), 4, guestName, "0207654321");
    }

    /**
     * Holds one save open until another thread deletes a booking, or for at most 300 ms. With the
     * shared lock no delete can happen meanwhile, so the save simply waits out the timeout.
     */
    private static final class HoldingBookingRepository extends BookingRepository {

        private final CountDownLatch saveHeld = new CountDownLatch(1);
        private final CountDownLatch deleted = new CountDownLatch(1);
        private volatile boolean holdNextSave;

        void holdNextSave() {
            holdNextSave = true;
        }

        void awaitHeldSave() throws InterruptedException {
            saveHeld.await();
        }

        @Override
        public Booking save(Booking booking) {
            if (holdNextSave) {
                holdNextSave = false;
                saveHeld.countDown();
                waitForADelete();
            }
            return super.save(booking);
        }

        @Override
        public void deleteById(Long id) {
            super.deleteById(id);
            deleted.countDown();
        }

        private void waitForADelete() {
            try {
                deleted.await(300, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while holding a save open", e);
            }
        }
    }
}
