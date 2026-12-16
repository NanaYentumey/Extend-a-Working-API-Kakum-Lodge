package com.kakum.lodge.model;

/**
 * What a guest asked to book. Two requests are the same request when their intents are equal;
 * this is how a retry is told apart from a different request sent with the same key.
 *
 * @param cabinId the cabin to book
 * @param stay the nights to book
 * @param guests how many people will stay
 * @param guestName who is booking
 * @param phone how to reach them
 */
public record BookingIntent(Long cabinId, StayPeriod stay, int guests, String guestName,
                            String phone) {

    /** Returns a new, not yet stored booking for this intent. */
    public Booking toBooking() {
        return new Booking(null, cabinId, stay.checkIn(), stay.checkOut(), guests, guestName,
                phone);
    }
}
