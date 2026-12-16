package com.kakum.lodge.exception;

/**
 * The request is valid but cannot be applied to the booking as it is now, for example cancelling
 * a stay that has already started.
 */
public class BookingStateConflictException extends RuntimeException {

    public BookingStateConflictException(String message) {
        super(message);
    }
}
