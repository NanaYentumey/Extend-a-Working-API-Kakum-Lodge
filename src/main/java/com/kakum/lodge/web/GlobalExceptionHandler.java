package com.kakum.lodge.web;

import com.kakum.lodge.exception.BadRequestException;
import com.kakum.lodge.exception.BookingRuleViolationException;
import com.kakum.lodge.exception.BookingStateConflictException;
import com.kakum.lodge.exception.CabinUnavailableException;
import com.kakum.lodge.exception.IdempotencyKeyReusedException;
import com.kakum.lodge.exception.InvalidIdempotencyKeyException;
import com.kakum.lodge.exception.NotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.MismatchedInputException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    /** The message of every 400 that lists the problem fields. */
    private static final String INVALID_REQUEST = "Invalid request";

    private final Clock clock;

    public record ApiError(Instant timestamp, int status, String error, String message, Map<String, String> fields) {}

    /** Creates the handler; errors are stamped with the same clock as the rest of the lodge. */
    public GlobalExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ApiError> notFound(NotFoundException ex) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage(), Map.of());
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ApiError> badRequest(BadRequestException ex) {
        return build(HttpStatus.BAD_REQUEST, ex.getMessage(), Map.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> invalid(MethodArgumentNotValidException ex) {
        Map<String, String> fields = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(f -> fields.put(f.getField(), f.getDefaultMessage()));
        return build(HttpStatus.BAD_REQUEST, INVALID_REQUEST, fields);
    }

    /** Returns 400 naming the field that breaks a booking rule, such as too many guests. */
    @ExceptionHandler(BookingRuleViolationException.class)
    public ResponseEntity<ApiError> ruleViolated(BookingRuleViolationException ex) {
        return build(HttpStatus.BAD_REQUEST, INVALID_REQUEST,
                Map.of(ex.getField(), ex.getMessage()));
    }

    /** Returns 400 naming the Idempotency-Key header when it is missing, blank or too long. */
    @ExceptionHandler(InvalidIdempotencyKeyException.class)
    public ResponseEntity<ApiError> invalidIdempotencyKey(InvalidIdempotencyKeyException ex) {
        return build(HttpStatus.BAD_REQUEST, INVALID_REQUEST,
                Map.of(IdempotencyHeaders.IDEMPOTENCY_KEY, ex.getMessage()));
    }

    /** Returns 409 when the requested nights are already booked; the message gives the dates. */
    @ExceptionHandler(CabinUnavailableException.class)
    public ResponseEntity<ApiError> cabinUnavailable(CabinUnavailableException ex) {
        return build(HttpStatus.CONFLICT, ex.getMessage(), Map.of());
    }

    /** Returns 409 when a valid request cannot apply to the booking as it is now. */
    @ExceptionHandler(BookingStateConflictException.class)
    public ResponseEntity<ApiError> bookingStateConflict(BookingStateConflictException ex) {
        return build(HttpStatus.CONFLICT, ex.getMessage(), Map.of());
    }

    /**
     * Returns 422 when a key is reused for a different request, as the IETF Idempotency-Key
     * draft specifies; this is the client's mistake, not a clash over dates, so it is not 409.
     */
    @ExceptionHandler(IdempotencyKeyReusedException.class)
    public ResponseEntity<ApiError> idempotencyKeyReused(IdempotencyKeyReusedException ex) {
        return build(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage(), Map.of());
    }

    /**
     * Gives an unreadable body (bad JSON, an impossible date) the field-level 400 on
     * {@link GuestEndpoint} controllers. The existing endpoints keep Spring's default response,
     * which the front desk already handles: rethrowing passes the exception on as if this
     * handler did not exist.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> unreadable(HttpMessageNotReadableException ex,
                                               HandlerMethod handler) {
        if (!isGuestEndpoint(handler)) {
            throw ex;
        }
        return build(HttpStatus.BAD_REQUEST, INVALID_REQUEST, unreadableFields(ex));
    }

    /**
     * Gives an id that is not a number the field-level 400 on {@link GuestEndpoint} controllers.
     * The existing endpoints keep Spring's default response, as for unreadable bodies.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> notANumber(MethodArgumentTypeMismatchException ex,
                                               HandlerMethod handler) {
        if (!isGuestEndpoint(handler)) {
            throw ex;
        }
        return build(HttpStatus.BAD_REQUEST, INVALID_REQUEST,
                Map.of(ex.getName(), "must be a number"));
    }

    private boolean isGuestEndpoint(HandlerMethod handler) {
        return handler.getBeanType().isAnnotationPresent(GuestEndpoint.class);
    }

    /**
     * Names the field Jackson could not read, or the whole body when no field is to blame: the
     * body is missing, is not JSON, or the bad value sits in an array rather than a named field.
     */
    private Map<String, String> unreadableFields(HttpMessageNotReadableException ex) {
        if (ex.getCause() instanceof JacksonException jackson) {
            String field = jackson.getPath().stream()
                    .map(JacksonException.Reference::getPropertyName)
                    .filter(Objects::nonNull)
                    .collect(Collectors.joining("."));
            if (!field.isEmpty()) {
                return Map.of(field, describeUnreadableValue(jackson));
            }
        }
        return Map.of("body", "must be a valid JSON object");
    }

    private String describeUnreadableValue(JacksonException ex) {
        boolean dateExpected = ex instanceof MismatchedInputException mismatch
                && LocalDate.class.equals(mismatch.getTargetType());
        return dateExpected ? "must be a real date written as yyyy-MM-dd"
                : "has a value this field cannot take";
    }

    private ResponseEntity<ApiError> build(HttpStatus status, String message, Map<String, String> fields) {
        return ResponseEntity.status(status)
                .body(new ApiError(Instant.now(clock), status.value(), status.getReasonPhrase(),
                        message, fields));
    }
}
