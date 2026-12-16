package com.kakum.lodge.controller;

import com.kakum.lodge.dto.BookingConfirmationResponse;
import com.kakum.lodge.dto.BookingOutcome;
import com.kakum.lodge.dto.CabinBookingRequest;
import com.kakum.lodge.service.CabinBookingService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Lets a guest book a cabin, safely, over an unreliable connection. */
@RestController
@RequestMapping("/api/cabins/{cabinId}/bookings")
public class CabinBookingController {

    /** The request header carrying the client's key for one booking attempt. */
    public static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

    /** The response header that marks a confirmation replayed for a retry. */
    public static final String REPLAYED_HEADER = "Idempotent-Replayed";

    private final CabinBookingService service;

    public CabinBookingController(CabinBookingService service) {
        this.service = service;
    }

    /**
     * Books the cabin and returns 201 with the booking's canonical location. A retry with the same
     * key and body returns the same 201, marked with {@value #REPLAYED_HEADER}.
     */
    @PostMapping
    public ResponseEntity<BookingConfirmationResponse> book(
            @PathVariable Long cabinId,
            @RequestHeader(name = IDEMPOTENCY_KEY_HEADER, required = false) String idempotencyKey,
            @Valid @RequestBody CabinBookingRequest request) {
        BookingOutcome outcome = service.book(cabinId, idempotencyKey, request);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/bookings/{id}").buildAndExpand(outcome.booking().id()).toUri();
        ResponseEntity.BodyBuilder response = ResponseEntity.created(location);
        if (outcome.replayed()) {
            response.header(REPLAYED_HEADER, "true");
        }
        return response.body(outcome.booking());
    }
}
