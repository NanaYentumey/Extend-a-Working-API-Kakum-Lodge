package com.kakum.lodge.exception;

import java.time.LocalDate;

/**
 * The cabin is already booked for some of the requested nights. The message gives the clashing
 * dates, never who holds them, so the guest can pick other dates.
 */
public class CabinUnavailableException extends RuntimeException {

    /**
     * Creates the exception for the booking that holds the nights.
     *
     * @param cabinId the cabin requested
     * @param bookedFrom the check-in date of the booking that holds the nights
     * @param bookedUntil the check-out date of that booking
     */
    public CabinUnavailableException(Long cabinId, LocalDate bookedFrom, LocalDate bookedUntil) {
        super("Cabin " + cabinId + " is already booked from " + bookedFrom + " to " + bookedUntil);
    }
}
