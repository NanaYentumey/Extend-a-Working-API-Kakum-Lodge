package com.kakum.lodge.service;

import com.kakum.lodge.model.Cabin;
import com.kakum.lodge.model.NightlyCharge;
import com.kakum.lodge.model.PriceQuote;
import com.kakum.lodge.model.StayPeriod;
import java.util.List;
import org.springframework.stereotype.Component;

/** Today's pricing: every night costs the cabin's nightly rate. */
@Component
public class FlatNightlyRatePricing implements PricingPolicy {

    @Override
    public PriceQuote quote(Cabin cabin, StayPeriod stay) {
        List<NightlyCharge> charges = stay.nightDates().stream()
                .map(night -> new NightlyCharge(night, cabin.getNightlyRate()))
                .toList();
        return PriceQuote.of(charges);
    }
}
