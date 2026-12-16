package com.kakum.lodge.model;

import java.time.Instant;

/**
 * One thing that happened to a booking, with the booking exactly as it was afterwards.
 *
 * <p>Events are never changed or removed, so the list of events for a booking is its history.
 *
 * @param type what happened
 * @param occurredAt when it happened
 * @param booking the booking's state after the event (for a deletion, its last state)
 * @param price the price that applied, or {@code null} if the cabin no longer exists or the
 *     stay is too long to price night by night
 * @param idempotencyKey the key a guest booking was made with, or {@code null}
 * @param reason why a booking was cancelled, or {@code null}
 */
public record BookingEvent(BookingEventType type, Instant occurredAt, Booking booking,
                           PriceQuote price, String idempotencyKey, String reason) {

    /** Records a booking made at the front desk. */
    public static BookingEvent created(Booking booking, PriceQuote price, Instant at) {
        return new BookingEvent(BookingEventType.CREATED, at, booking, price, null, null);
    }

    /** Records a booking a guest made with an idempotency key. */
    public static BookingEvent guestBooked(Booking booking, PriceQuote price, Instant at,
                                           IdempotencyKey key) {
        return new BookingEvent(BookingEventType.CREATED, at, booking, price, key.value(), null);
    }

    /** Records a change made at the front desk. */
    public static BookingEvent changed(Booking booking, PriceQuote price, Instant at) {
        return new BookingEvent(BookingEventType.CHANGED, at, booking, price, null, null);
    }

    /** Records a guest's cancellation and why they cancelled. */
    public static BookingEvent cancelled(Booking booking, PriceQuote price, Instant at,
                                         String reason) {
        return new BookingEvent(BookingEventType.CANCELLED, at, booking, price, null, reason);
    }

    /** Records a deletion made at the front desk. */
    public static BookingEvent deleted(Booking booking, PriceQuote price, Instant at) {
        return new BookingEvent(BookingEventType.DELETED, at, booking, price, null, null);
    }

    /** Returns the id of the booking this event belongs to. */
    public Long bookingId() {
        return booking.getId();
    }
}
