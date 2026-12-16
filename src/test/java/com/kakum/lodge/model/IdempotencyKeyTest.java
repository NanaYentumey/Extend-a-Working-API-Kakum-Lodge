package com.kakum.lodge.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.kakum.lodge.exception.InvalidIdempotencyKeyException;
import org.junit.jupiter.api.Test;

class IdempotencyKeyTest {

    @Test
    void acceptsAKeyOfTheMaximumLength() {
        String longest = "k".repeat(IdempotencyKey.MAX_LENGTH);

        assertEquals(longest, new IdempotencyKey(longest).value());
    }

    @Test
    void rejectsAMissingKey() {
        assertThrows(InvalidIdempotencyKeyException.class, () -> new IdempotencyKey(null));
    }

    @Test
    void rejectsABlankKey() {
        assertThrows(InvalidIdempotencyKeyException.class, () -> new IdempotencyKey(" \t"));
    }

    @Test
    void rejectsAKeyLongerThanTheMaximum() {
        String tooLong = "k".repeat(IdempotencyKey.MAX_LENGTH + 1);

        assertThrows(InvalidIdempotencyKeyException.class, () -> new IdempotencyKey(tooLong));
    }

    @Test
    void keysWithTheSameValueAreTheSameKey() {
        assertEquals(new IdempotencyKey("abc"), new IdempotencyKey("abc"));
    }
}
