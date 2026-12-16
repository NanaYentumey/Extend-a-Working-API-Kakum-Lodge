package com.kakum.lodge.exception;

import com.kakum.lodge.model.StayPeriod;

/**
 * The cabin is already booked for some of the requested nights. The message gives the clashing
 * dates, never who holds them, so the guest can pick other dates.
 */
public class CabinUnavailableException extends RuntimeException {

    public CabinUnavailableException(Long cabinId, StayPeriod booked) {
        super("Cabin " + cabinId + " is already booked from " + booked.checkIn()
                + " to " + booked.checkOut());
    }
}
