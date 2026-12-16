package com.kakum.lodge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * A guest's request to cancel a booking.
 *
 * @param reason why the guest is cancelling, kept in the booking's history for disputes
 */
public record CancellationRequest(@NotBlank @Size(max = 500) String reason) {
}
