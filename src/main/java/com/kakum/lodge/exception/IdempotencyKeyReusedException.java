package com.kakum.lodge.exception;

/**
 * The idempotency key was already used for a different request. The client must send a new key
 * for a new booking; reusing one would otherwise hide the second request behind the first.
 */
public class IdempotencyKeyReusedException extends RuntimeException {

    /** Creates the exception with a message telling the client to send a new key. */
    public IdempotencyKeyReusedException() {
        super("This Idempotency-Key was already used for a different booking request."
                + " Send a new key for a new booking.");
    }
}
