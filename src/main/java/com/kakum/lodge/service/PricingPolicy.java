package com.kakum.lodge.service;

import com.kakum.lodge.model.Cabin;
import com.kakum.lodge.model.PriceQuote;
import com.kakum.lodge.model.StayPeriod;

/**
 * Decides what a stay in a cabin costs.
 *
 * <p>Booking code depends only on this interface. Seasonal pricing, where the nightly rate depends
 * on the date, is added by registering a different implementation; nothing that books, stores or
 * returns bookings has to change.
 */
public interface PricingPolicy {

    /**
     * Prices every night of a stay.
     *
     * @param cabin the cabin being booked
     * @param stay the nights being booked
     * @return one charge per night of {@code stay}, and their total
     */
    PriceQuote quote(Cabin cabin, StayPeriod stay);
}
