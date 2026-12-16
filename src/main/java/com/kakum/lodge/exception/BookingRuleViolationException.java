package com.kakum.lodge.exception;

/**
 * A request field breaks a booking rule that depends on the lodge's data, such as more guests
 * than the cabin sleeps. The client must change {@link #getField() the field} before retrying.
 */
public class BookingRuleViolationException extends RuntimeException {

    private final String field;

    /**
     * Creates the exception.
     *
     * @param field the request field that breaks the rule, as the client named it
     * @param message what is wrong with it, for the client to read
     */
    public BookingRuleViolationException(String field, String message) {
        super(message);
        this.field = field;
    }

    /** Returns the name of the request field that breaks the rule. */
    public String getField() {
        return field;
    }
}
