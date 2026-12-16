package com.kakum.lodge.model;

/** What happened to a booking. */
public enum BookingEventType {
    /** The booking was made, at the front desk or by a guest. */
    CREATED,
    /** The front desk changed the booking. */
    CHANGED,
    /** The guest cancelled the booking. */
    CANCELLED,
    /** The front desk deleted the booking. */
    DELETED
}
