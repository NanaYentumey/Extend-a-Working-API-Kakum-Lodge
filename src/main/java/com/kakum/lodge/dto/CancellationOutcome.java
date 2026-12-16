package com.kakum.lodge.dto;

/**
 * The result of a cancellation request.
 *
 * @param cancellation the booking's cancellation
 * @param created {@code true} if this request cancelled the booking, {@code false} if an earlier
 *     identical request already had
 */
public record CancellationOutcome(CancellationResponse cancellation, boolean created) {
}
