package com.kakum.lodge.controller;

import com.kakum.lodge.dto.CancellationOutcome;
import com.kakum.lodge.dto.CancellationRequest;
import com.kakum.lodge.dto.CancellationResponse;
import com.kakum.lodge.service.CancellationService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Lets a guest cancel a booking, as a resource that can be safely PUT again. */
@RestController
@RequestMapping("/api/bookings/{bookingId}/cancellation")
public class CancellationController {

    private final CancellationService service;

    public CancellationController(CancellationService service) {
        this.service = service;
    }

    /** Cancels the booking: 201 the first time, 200 when the same cancellation is repeated. */
    @PutMapping
    public ResponseEntity<CancellationResponse> cancel(
            @PathVariable Long bookingId, @Valid @RequestBody CancellationRequest request) {
        CancellationOutcome outcome = service.cancel(bookingId, request);
        if (!outcome.created()) {
            return ResponseEntity.ok(outcome.cancellation());
        }
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().build().toUri();
        return ResponseEntity.created(location).body(outcome.cancellation());
    }

    /** Returns the booking's cancellation. */
    @GetMapping
    public CancellationResponse get(@PathVariable Long bookingId) {
        return service.get(bookingId);
    }
}
