package com.kakum.lodge.dto;

import java.time.Instant;

/**
 * A booking's cancellation.
 *
 * @param bookingId the booking that was cancelled
 * @param reason why the guest cancelled
 * @param cancelledAt when it was cancelled
 */
public record CancellationResponse(Long bookingId, String reason, Instant cancelledAt) {
}
