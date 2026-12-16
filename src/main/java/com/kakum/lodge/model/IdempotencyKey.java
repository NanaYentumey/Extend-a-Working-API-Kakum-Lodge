package com.kakum.lodge.model;

import com.kakum.lodge.exception.InvalidIdempotencyKeyException;

/**
 * The client's name for one booking attempt. A client sends a new key for each attempt and the
 * same key when it retries that attempt, so the server can tell a retry from a new request.
 *
 * @param value an opaque string of 1 to {@value #MAX_LENGTH} characters, such as a UUID
 */
public record IdempotencyKey(String value) {

    /** The longest key accepted. */
    public static final int MAX_LENGTH = 255;

    /**
     * Creates a key.
     *
     * @throws InvalidIdempotencyKeyException if {@code value} is missing, blank or too long
     */
    public IdempotencyKey {
        if (value == null || value.isBlank()) {
            throw new InvalidIdempotencyKeyException("must not be blank");
        }
        if (value.length() > MAX_LENGTH) {
            throw new InvalidIdempotencyKeyException(
                    "size must be at most " + MAX_LENGTH + " characters");
        }
    }
}
