package com.kakum.lodge.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.kakum.lodge.model.Cabin;
import com.kakum.lodge.model.NightlyCharge;
import com.kakum.lodge.model.PriceQuote;
import com.kakum.lodge.model.StayPeriod;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class FlatNightlyRatePricingTest {

    private static final Cabin CANOPY = new Cabin(1L, "Canopy", 2, new BigDecimal("650.00"));

    private final PricingPolicy pricing = new FlatNightlyRatePricing();

    @Test
    void chargesTheCabinRateForEveryNight() {
        PriceQuote quote = pricing.quote(CANOPY, stay("2027-01-08", "2027-01-11"));

        assertEquals(
                List.of(charge("2027-01-08"), charge("2027-01-09"), charge("2027-01-10")),
                quote.nightlyCharges());
    }

    @Test
    void totalIsTheSumOfTheNightlyCharges() {
        PriceQuote quote = pricing.quote(CANOPY, stay("2027-01-08", "2027-01-11"));

        assertEquals(new BigDecimal("1950.00"), quote.total());
    }

    @Test
    void aOneNightStayCostsOneNightlyRate() {
        PriceQuote quote = pricing.quote(CANOPY, stay("2027-01-08", "2027-01-09"));

        assertEquals(new BigDecimal("650.00"), quote.total());
    }

    private static NightlyCharge charge(String night) {
        return new NightlyCharge(LocalDate.parse(night), new BigDecimal("650.00"));
    }

    private static StayPeriod stay(String checkIn, String checkOut) {
        return new StayPeriod(LocalDate.parse(checkIn), LocalDate.parse(checkOut));
    }
}
