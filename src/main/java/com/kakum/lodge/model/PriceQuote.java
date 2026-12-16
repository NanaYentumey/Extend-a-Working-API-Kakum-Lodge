package com.kakum.lodge.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * The price of a stay, night by night.
 *
 * <p>Keeping one charge per night means rates that vary by date (seasonal pricing) need no change
 * to this type or to anything that reads it.
 *
 * @param nightlyCharges one charge per night, in date order
 * @param total the sum of the nightly charges
 */
public record PriceQuote(List<NightlyCharge> nightlyCharges, BigDecimal total) {

    /** Creates a quote, keeping an unmodifiable copy of the charges. */
    public PriceQuote {
        nightlyCharges = List.copyOf(nightlyCharges);
    }

    /** Returns a quote whose total is the sum of {@code nightlyCharges}. */
    public static PriceQuote of(List<NightlyCharge> nightlyCharges) {
        BigDecimal total = nightlyCharges.stream()
                .map(NightlyCharge::rate)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new PriceQuote(nightlyCharges, total);
    }
}
