package com.kakum.lodge.controller;

import com.kakum.lodge.dto.BookingHistoryEntryResponse;
import com.kakum.lodge.service.BookingHistoryService;
import com.kakum.lodge.web.GlobalExceptionHandler.ApiError;
import com.kakum.lodge.web.GuestEndpoint;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lets anyone reconstruct what happened to a booking, even after it was cancelled or deleted. */
@Tag(name = "Booking history", description = "Reconstruct a disputed stay")
@GuestEndpoint
@RestController
@RequestMapping("/api/bookings/{bookingId}/history")
public class BookingHistoryController {

    private final BookingHistoryService service;

    /** Creates the controller around the service that keeps booking history. */
    public BookingHistoryController(BookingHistoryService service) {
        this.service = service;
    }

    /** Returns every recorded event for a booking, oldest first. */
    @Operation(summary = "List what happened to a booking",
            description = "Every recorded event for the booking, oldest first, each with the"
                    + " booking as it was afterwards and the price that applied. Works after the"
                    + " booking is cancelled or deleted. A seeded booking that has not changed"
                    + " since startup has an empty history.")
    @ApiResponse(responseCode = "200", description = "The booking's events, oldest first",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    array = @ArraySchema(
                            schema = @Schema(implementation = BookingHistoryEntryResponse.class))))
    @ApiResponse(responseCode = "400", description = "The booking id is not a number",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class),
                    examples = @ExampleObject(value = ApiDocs.ID_NOT_A_NUMBER)))
    @ApiResponse(responseCode = "404",
            description = "No booking with this id is active or has ever been recorded",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class),
                    examples = @ExampleObject(value = ApiDocs.BOOKING_NOT_FOUND)))
    @GetMapping
    public List<BookingHistoryEntryResponse> history(@PathVariable Long bookingId) {
        return service.historyOf(bookingId);
    }
}
