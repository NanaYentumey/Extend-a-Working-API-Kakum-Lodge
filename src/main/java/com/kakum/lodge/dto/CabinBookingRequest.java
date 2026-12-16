package com.kakum.lodge.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * A guest's request to book a cabin. The cabin comes from the URI and the price is always
 * calculated by the server, so neither is part of the request.
 *
 * @param checkIn the first night, today or later
 * @param checkOut the day the guest leaves, after {@code checkIn}
 * @param guests how many people will stay, at most the cabin's {@code sleeps}
 * @param guestName who is booking
 * @param phone how to reach them
 */
@CheckOutAfterCheckIn
public record CabinBookingRequest(
        @NotNull LocalDate checkIn,
        @NotNull LocalDate checkOut,
        @Min(1) int guests,
        @NotBlank @Size(max = 100) String guestName,
        @NotBlank @Size(max = 30) String phone) {
}
