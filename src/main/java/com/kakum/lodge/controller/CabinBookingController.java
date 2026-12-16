package com.kakum.lodge.controller;

import com.kakum.lodge.dto.BookingConfirmationResponse;
import com.kakum.lodge.dto.BookingOutcome;
import com.kakum.lodge.dto.CabinBookingRequest;
import com.kakum.lodge.model.IdempotencyKey;
import com.kakum.lodge.service.BookingRules;
import com.kakum.lodge.service.CabinBookingService;
import com.kakum.lodge.web.GlobalExceptionHandler.ApiError;
import com.kakum.lodge.web.GuestEndpoint;
import com.kakum.lodge.web.IdempotencyHeaders;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Lets a guest book a cabin, safely, over an unreliable connection. */
@Tag(name = "Guest booking", description = "Book a cabin safely over an unreliable connection")
@GuestEndpoint
@RestController
@RequestMapping("/api/cabins/{cabinId}/bookings")
public class CabinBookingController {

    private final CabinBookingService service;

    /** Creates the controller around the service that books cabins for guests. */
    public CabinBookingController(CabinBookingService service) {
        this.service = service;
    }

    /**
     * Books the cabin and returns 201 with the booking's canonical location. A retry with the same
     * key and body returns the same 201, marked with {@value IdempotencyHeaders#REPLAYED}.
     */
    @Operation(summary = "Book a cabin for a range of nights",
            description = "Books the nights from checkIn up to, but not including, checkOut."
                    + " The price is calculated by the server, one charge per night."
                    + " Send a new Idempotency-Key (for example a UUID) for each booking attempt"
                    + " and the same key when retrying it: a retry with the same key and body"
                    + " creates nothing and returns the original 201, marked"
                    + " Idempotent-Replayed: true.")
    @ApiResponse(responseCode = "201",
            description = "Booked; or, for a retry, the original booking replayed",
            headers = {
                @Header(name = "Location", description = "The booking's URI, /api/bookings/{id}",
                        schema = @Schema(type = "string", format = "uri")),
                @Header(name = IdempotencyHeaders.REPLAYED,
                        description = "Present, with the value true, only on a replay",
                        schema = @Schema(type = "string", allowableValues = "true"))
            },
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = BookingConfirmationResponse.class)))
    @ApiResponse(responseCode = "400",
            description = "Invalid input; fields names each problem. Covers missing or invalid"
                    + " fields, check-out not after check-in, check-in before today, a stay"
                    + " longer than " + BookingRules.MAX_NIGHTS + " nights, more guests"
                    + " than the cabin sleeps, an unreadable body or date, a cabin id that is"
                    + " not a number, and a missing, blank or over-long Idempotency-Key.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class),
                    examples = {
                        @ExampleObject(name = "Invalid fields", value = ApiDocs.INVALID_FIELDS),
                        @ExampleObject(name = "Too many guests", value = ApiDocs.TOO_MANY_GUESTS),
                        @ExampleObject(name = "Unreadable date", value = ApiDocs.UNREADABLE_DATE),
                        @ExampleObject(name = "Missing key", value = ApiDocs.MISSING_KEY)
                    }))
    @ApiResponse(responseCode = "404", description = "No cabin with this id",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class),
                    examples = @ExampleObject(value = ApiDocs.CABIN_NOT_FOUND)))
    @ApiResponse(responseCode = "409",
            description = "Some of the nights are already booked; the message gives the dates"
                    + " taken, never who holds them. Choose other dates.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class),
                    examples = @ExampleObject(value = ApiDocs.DATES_TAKEN)))
    @ApiResponse(responseCode = "422",
            description = "This Idempotency-Key was already used for a different request."
                    + " Nothing was booked; send a new key for a new booking.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class),
                    examples = @ExampleObject(value = ApiDocs.KEY_REUSED)))
    @PostMapping
    public ResponseEntity<BookingConfirmationResponse> book(
            @Parameter(description = "The cabin to book") @PathVariable Long cabinId,
            @Parameter(name = IdempotencyHeaders.IDEMPOTENCY_KEY, in = ParameterIn.HEADER,
                    required = true,
                    description = "Your name for this booking attempt: new for each attempt,"
                            + " the same when retrying it. 1 to " + IdempotencyKey.MAX_LENGTH
                            + " characters.",
                    schema = @Schema(type = "string", maxLength = IdempotencyKey.MAX_LENGTH,
                            example = "6f1d2c1e-7b0a-4a39-9a51-3c2b8f0e4d11"))
            @RequestHeader(name = IdempotencyHeaders.IDEMPOTENCY_KEY, required = false)
            String idempotencyKey,
            @Valid @RequestBody CabinBookingRequest request) {
        BookingOutcome outcome = service.book(cabinId, idempotencyKey, request);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/bookings/{id}").buildAndExpand(outcome.booking().id()).toUri();
        ResponseEntity.BodyBuilder response = ResponseEntity.created(location);
        if (outcome.replayed()) {
            response.header(IdempotencyHeaders.REPLAYED, "true");
        }
        return response.body(outcome.booking());
    }
}
