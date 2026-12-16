package com.kakum.lodge.dto;

/**
 * The result of a cancellation request: the cancellation, and whether an identical earlier
 * request had already made it.
 *
 * @param cancellation the booking's cancellation
 * @param repeated {@code true} if an earlier identical request cancelled the booking and this one
 *     changed nothing
 */
public record CancellationOutcome(CancellationResponse cancellation, boolean repeated) {

    /** Returns the outcome of a request that cancelled the booking. */
    public static CancellationOutcome cancelled(CancellationResponse cancellation) {
        return new CancellationOutcome(cancellation, false);
    }

    /** Returns the outcome of a repeat, carrying the original cancellation. */
    public static CancellationOutcome repeated(CancellationResponse cancellation) {
        return new CancellationOutcome(cancellation, true);
    }
}
