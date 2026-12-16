package com.kakum.lodge.exception;

public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) { super(message); }

    /** Returns the exception for a booking id that matches no booking. */
    public static NotFoundException booking(Long id) {
        return new NotFoundException("Booking " + id + " not found");
    }

    /** Returns the exception for a cabin id that matches no cabin. */
    public static NotFoundException cabin(Long id) {
        return new NotFoundException("Cabin " + id + " not found");
    }
}
