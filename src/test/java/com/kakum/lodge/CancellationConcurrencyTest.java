package com.kakum.lodge;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.kakum.lodge.dto.CancellationOutcome;
import com.kakum.lodge.dto.CancellationRequest;
import com.kakum.lodge.service.BookingHistoryService;
import com.kakum.lodge.service.CancellationService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;

/** Sends several identical cancellations for the same booking at the same moment. */
@SpringBootTest
@Import(FixedClockConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CancellationConcurrencyTest {

    private static final int COPIES = 8;

    private static final CancellationRequest CHANGE_OF_PLANS =
            new CancellationRequest("Change of plans");

    @Autowired
    private CancellationService cancellations;

    @Autowired
    private BookingHistoryService history;

    @Test
    void identicalCancellationsArrivingTogetherCancelOnce() throws Exception {
        Callable<CancellationOutcome> cancel = () -> cancellations.cancel(1L, CHANGE_OF_PLANS);
        List<Future<CancellationOutcome>> outcomes =
                runTogether(Collections.nCopies(COPIES, cancel));

        long cancelledNow = 0;
        for (Future<CancellationOutcome> outcome : outcomes) {
            cancelledNow += outcome.get().repeated() ? 0 : 1;
        }
        assertEquals(1, cancelledNow);
        assertEquals(1, history.historyOf(1L).size());
    }

    /** Starts every call, releases them at once and returns their futures. */
    private static <T> List<Future<T>> runTogether(List<Callable<T>> calls) {
        CountDownLatch start = new CountDownLatch(1);
        List<Future<T>> futures = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(calls.size())) {
            for (Callable<T> call : calls) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return call.call();
                }));
            }
            start.countDown();
        }
        return futures;
    }
}
