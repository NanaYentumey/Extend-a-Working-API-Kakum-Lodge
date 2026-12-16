package com.kakum.lodge.dto;

/**
 * The result of a booking request: the confirmation, and whether it was replayed for a retry
 * rather than created by this request.
 *
 * @param booking the confirmation to send to the client
 * @param replayed {@code true} if an earlier request with the same key created the booking
 */
public record BookingOutcome(BookingConfirmationResponse booking, boolean replayed) {

    /** Returns the outcome of a request that created a new booking. */
    public static BookingOutcome created(BookingConfirmationResponse booking) {
        return new BookingOutcome(booking, false);
    }

    /** Returns the outcome of a retry, carrying the original confirmation. */
    public static BookingOutcome replayed(BookingConfirmationResponse booking) {
        return new BookingOutcome(booking, true);
    }
}
