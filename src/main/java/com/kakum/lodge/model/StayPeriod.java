package com.kakum.lodge.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

/**
 * The nights a guest stays: from {@code checkIn} up to, but not including, {@code checkOut}.
 *
 * <p>Treating the check-out day as free lets one guest check out on the day the next checks in.
 *
 * @param checkIn the first night of the stay
 * @param checkOut the day the guest leaves; must be after {@code checkIn}
 */
public record StayPeriod(LocalDate checkIn, LocalDate checkOut) {

    /**
     * Creates a stay period.
     *
     * @throws IllegalArgumentException if {@code checkOut} is not after {@code checkIn}
     */
    public StayPeriod {
        Objects.requireNonNull(checkIn, "checkIn");
        Objects.requireNonNull(checkOut, "checkOut");
        if (!checkOut.isAfter(checkIn)) {
            throw new IllegalArgumentException(
                    "Check-out " + checkOut + " must be after check-in " + checkIn);
        }
    }

    /** Returns the stay period of an existing booking. */
    public static StayPeriod of(Booking booking) {
        return new StayPeriod(booking.getCheckIn(), booking.getCheckOut());
    }

    /** Returns whether this stay shares at least one night with {@code other}. */
    public boolean overlaps(StayPeriod other) {
        return checkIn.isBefore(other.checkOut) && other.checkIn.isBefore(checkOut);
    }

    /**
     * Returns the number of nights in the stay. It is a {@code long} because a date far in the
     * future can be millions of years away, more nights than an {@code int} holds.
     */
    public long nights() {
        return ChronoUnit.DAYS.between(checkIn, checkOut);
    }

    /** Returns the date of each night, in order. */
    public List<LocalDate> nightDates() {
        return checkIn.datesUntil(checkOut).toList();
    }
}
