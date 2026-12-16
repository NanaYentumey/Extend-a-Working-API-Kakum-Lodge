package com.kakum.lodge.controller;

/**
 * Example error bodies and shared descriptions for the OpenAPI description. The examples show the
 * {@code ApiError} shape produced by {@link com.kakum.lodge.web.GlobalExceptionHandler}.
 */
final class ApiDocs {

    static final String ID_NOT_A_NUMBER = """
            {"timestamp":"2026-12-16T14:05:00Z","status":400,"error":"Bad Request",
             "message":"Invalid request","fields":{"bookingId":"must be a number"}}""";

    /** The existing endpoints' 400 for an id such as "abc", kept as Spring Boot answers it. */
    static final String LEGACY_ID_NOT_A_NUMBER = "An id, in the path or the cabinId filter, is not"
            + " a number. This gets Spring Boot's default error body (timestamp, status, error,"
            + " path).";

    static final String INVALID_FIELDS = """
            {"timestamp":"2026-12-16T14:05:00Z","status":400,"error":"Bad Request",
             "message":"Invalid request","fields":{"checkOut":"must be after checkIn",
             "guests":"must be greater than or equal to 1"}}""";

    static final String MISSING_KEY = """
            {"timestamp":"2026-12-16T14:05:00Z","status":400,"error":"Bad Request",
             "message":"Invalid request","fields":{"Idempotency-Key":"must not be blank"}}""";

    static final String TOO_MANY_GUESTS = """
            {"timestamp":"2026-12-16T14:05:00Z","status":400,"error":"Bad Request",
             "message":"Invalid request","fields":{"guests":"Cabin 1 sleeps at most 2"}}""";

    static final String UNREADABLE_DATE = """
            {"timestamp":"2026-12-16T14:05:00Z","status":400,"error":"Bad Request",
             "message":"Invalid request",
             "fields":{"checkIn":"has a value that cannot be read; dates use yyyy-MM-dd"}}""";

    static final String CHECK_OUT_NOT_AFTER_CHECK_IN = """
            {"timestamp":"2026-12-16T14:05:00Z","status":400,"error":"Bad Request",
             "message":"Check-out must be after check-in","fields":{}}""";

    static final String CABIN_NOT_FOUND = """
            {"timestamp":"2026-12-16T14:05:00Z","status":404,"error":"Not Found",
             "message":"Cabin 99 not found","fields":{}}""";

    static final String BOOKING_NOT_FOUND = """
            {"timestamp":"2026-12-16T14:05:00Z","status":404,"error":"Not Found",
             "message":"Booking 99 not found","fields":{}}""";

    static final String DATES_TAKEN = """
            {"timestamp":"2026-12-16T14:05:00Z","status":409,"error":"Conflict",
             "message":"Cabin 2 is already booked from 2026-12-20 to 2026-12-23","fields":{}}""";

    static final String STAY_STARTED = """
            {"timestamp":"2026-12-16T14:05:00Z","status":409,"error":"Conflict",
             "message":"Booking 3 can no longer be cancelled: the stay started on 2026-12-10",
             "fields":{}}""";

    static final String DIFFERENT_REASON = """
            {"timestamp":"2026-12-16T14:05:00Z","status":409,"error":"Conflict",
             "message":"Booking 1 was already cancelled for a different reason","fields":{}}""";

    static final String KEY_REUSED = """
            {"timestamp":"2026-12-16T14:05:00Z","status":422,"error":"Unprocessable Content",
             "message":"This Idempotency-Key was already used for a different booking request.\
             Send a new key for a new booking.","fields":{}}""";

    /** The existing endpoints' 400, described as it behaves, which is kept unchanged. */
    static final String LEGACY_BAD_REQUEST = "Invalid input. Failed field validation lists each"
            + " field in fields; a business rule (such as check-out not after check-in) is"
            + " explained in message. A body that is not valid JSON, an impossible date, or an id"
            + " that is not a number gets Spring Boot's default error body (timestamp, status,"
            + " error, path) instead.";

    private ApiDocs() {
    }
}
