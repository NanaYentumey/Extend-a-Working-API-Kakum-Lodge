package com.kakum.lodge.web;

/** The HTTP headers that make booking safe to retry. */
public final class IdempotencyHeaders {

    /** The request header carrying the client's key for one booking attempt. */
    public static final String IDEMPOTENCY_KEY = "Idempotency-Key";

    /** The response header that marks a confirmation replayed for a retry. */
    public static final String REPLAYED = "Idempotent-Replayed";

    private IdempotencyHeaders() {
    }
}
