package com.kakum.lodge.service;

import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/**
 * Lets one change to bookings happen at a time: a guest booking, a cancellation, or a front-desk
 * create, change or delete. Each of them checks the stored bookings and then writes, and without
 * this lock two of them could interleave, for example a front-desk change saving a booking back
 * after a guest had just cancelled it.
 */
@Component
public class BookingWriteLock {

    private final ReentrantLock lock = new ReentrantLock();

    /** Runs {@code change} while no other booking change runs, and returns its result. */
    public <T> T call(Supplier<T> change) {
        lock.lock();
        try {
            return change.get();
        } finally {
            lock.unlock();
        }
    }

    /** Runs {@code change} while no other booking change runs. */
    public void run(Runnable change) {
        call(() -> {
            change.run();
            return null;
        });
    }
}
