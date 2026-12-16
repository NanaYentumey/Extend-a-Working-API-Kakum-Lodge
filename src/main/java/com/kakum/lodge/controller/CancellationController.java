package com.kakum.lodge.controller;

import com.kakum.lodge.dto.CancellationOutcome;
import com.kakum.lodge.dto.CancellationRequest;
import com.kakum.lodge.dto.CancellationResponse;
import com.kakum.lodge.service.CancellationService;
import com.kakum.lodge.web.GlobalExceptionHandler.ApiError;
import com.kakum.lodge.web.GuestEndpoint;
import io.swagger.v3.oas.annotations.Operation;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Lets a guest cancel a booking, as a resource that can be safely PUT again. */
@Tag(name = "Guest cancellation",
        description = "Cancel a booking before check-in day, keeping its history")
@GuestEndpoint
@RestController
@RequestMapping("/api/bookings/{bookingId}/cancellation")
public class CancellationController {

    private final CancellationService service;

    /** Creates the controller around the service that cancels guest bookings. */
    public CancellationController(CancellationService service) {
        this.service = service;
    }

    /** Cancels the booking: 201 the first time, 200 when the same cancellation is repeated. */
    @Operation(summary = "Cancel a booking",
            description = "Cancels the booking before its check-in day. Its nights become free"
                    + " and it leaves the active booking list (GET /api/bookings/{id} returns 404),"
                    + " but the cancellation, reason and agreed price stay in its history."
                    + " Repeating the same request is safe: it changes nothing and returns 200.")
    @ApiResponse(responseCode = "201", description = "Cancelled by this request",
            headers = @Header(name = "Location",
                    description = "This cancellation's URI",
                    schema = @Schema(type = "string", format = "uri")),
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = CancellationResponse.class)))
    @ApiResponse(responseCode = "200",
            description = "Already cancelled by an identical earlier request; nothing changed",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = CancellationResponse.class)))
    @ApiResponse(responseCode = "400",
            description = "Missing or blank reason, an unreadable body, or a booking id that is"
                    + " not a number",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404",
            description = "No active or cancelled booking with this id",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class),
                    examples = @ExampleObject(value = ApiDocs.BOOKING_NOT_FOUND)))
    @ApiResponse(responseCode = "409",
            description = "The stay has already started, or the booking was already cancelled"
                    + " for a different reason",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class),
                    examples = {
                        @ExampleObject(name = "Stay started", value = ApiDocs.STAY_STARTED),
                        @ExampleObject(name = "Different reason", value = ApiDocs.DIFFERENT_REASON)
                    }))
    @PutMapping
    public ResponseEntity<CancellationResponse> cancel(
            @PathVariable Long bookingId, @Valid @RequestBody CancellationRequest request) {
        CancellationOutcome outcome = service.cancel(bookingId, request);
        if (outcome.repeated()) {
            return ResponseEntity.ok(outcome.cancellation());
        }
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().build().toUri();
        return ResponseEntity.created(location).body(outcome.cancellation());
    }

    /** Returns the booking's cancellation. */
    @Operation(summary = "Read a booking's cancellation")
    @ApiResponse(responseCode = "200", description = "The cancellation",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = CancellationResponse.class)))
    @ApiResponse(responseCode = "400", description = "The booking id is not a number",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class),
                    examples = @ExampleObject(value = ApiDocs.ID_NOT_A_NUMBER)))
    @ApiResponse(responseCode = "404", description = "The booking has not been cancelled",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class)))
    @GetMapping
    public CancellationResponse get(@PathVariable Long bookingId) {
        return service.get(bookingId);
    }
}
