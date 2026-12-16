package com.kakum.lodge.model;

/**
 * Remembers which booking a key created and the request it was created from.
 *
 * @param key the key the booking was made with
 * @param intent the request the key was first used for
 * @param bookingId the booking that request created
 */
public record IdempotencyRecord(IdempotencyKey key, BookingIntent intent, Long bookingId) {
}
