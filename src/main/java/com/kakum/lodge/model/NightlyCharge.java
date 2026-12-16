package com.kakum.lodge.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * The rate charged for one night of a stay.
 *
 * @param date the night being charged
 * @param rate the amount charged for that night
 */
public record NightlyCharge(LocalDate date, BigDecimal rate) {

    /** Creates a nightly charge; both values are required. */
    public NightlyCharge {
        Objects.requireNonNull(date, "date");
        Objects.requireNonNull(rate, "rate");
    }
}
