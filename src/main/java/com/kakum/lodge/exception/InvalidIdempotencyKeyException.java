package com.kakum.lodge.exception;

/** The client sent no usable idempotency key, so the request cannot be made safe to retry. */
public class InvalidIdempotencyKeyException extends RuntimeException {

    public InvalidIdempotencyKeyException(String message) {
        super(message);
    }
}
