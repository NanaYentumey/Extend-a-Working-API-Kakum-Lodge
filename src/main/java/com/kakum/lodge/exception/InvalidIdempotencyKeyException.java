package com.kakum.lodge.exception;

/** The client sent no usable idempotency key, so the request cannot be made safe to retry. */
public class InvalidIdempotencyKeyException extends RuntimeException {

    /**
     * Creates the exception.
     *
     * @param message what is wrong with the key, for the client to read
     */
    public InvalidIdempotencyKeyException(String message) {
        super(message);
    }
}
