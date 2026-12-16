package com.kakum.lodge.dto;

import java.time.Instant;
import java.time.LocalDate;

/**
 * A guest booking as it was confirmed. A retry with the same idempotency key receives exactly
 * this again.
 *
 * @param id the booking id; the booking is also at {@code /api/bookings/{id}}
 * @param cabinId the cabin booked
 * @param checkIn the first night
 * @param checkOut the day the guest leaves
 * @param nights how many nights are booked
 * @param guests how many people will stay
 * @param guestName who booked
 * @param phone how to reach them
 * @param price the price agreed for each night, and the total
 * @param bookedAt when the booking was made
 */
public record BookingConfirmationResponse(Long id, Long cabinId, LocalDate checkIn,
                                          LocalDate checkOut, int nights, int guests,
                                          String guestName, String phone, PriceResponse price,
                                          Instant bookedAt) {
}
