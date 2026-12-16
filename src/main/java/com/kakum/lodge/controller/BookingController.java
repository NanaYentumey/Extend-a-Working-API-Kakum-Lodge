package com.kakum.lodge.controller;

import com.kakum.lodge.dto.BookingRequest;
import com.kakum.lodge.dto.BookingResponse;
import com.kakum.lodge.service.BookingService;
import com.kakum.lodge.web.GlobalExceptionHandler.ApiError;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService service;

    public BookingController(BookingService service) { this.service = service; }

    @ApiResponse(responseCode = "200",
            description = "The bookings, for one cabin if cabinId is given",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    array = @ArraySchema(
                            schema = @Schema(implementation = BookingResponse.class))))
    @ApiResponse(responseCode = "400", description = ApiDocs.LEGACY_ID_NOT_A_NUMBER)
    @GetMapping
    public List<BookingResponse> list(@RequestParam(required = false) Long cabinId) {
        return service.list(cabinId);
    }

    @ApiResponse(responseCode = "200", description = "The booking",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = BookingResponse.class)))
    @ApiResponse(responseCode = "400", description = ApiDocs.LEGACY_ID_NOT_A_NUMBER)
    @ApiResponse(responseCode = "404", description = "No booking with this id",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class),
                    examples = @ExampleObject(value = ApiDocs.BOOKING_NOT_FOUND)))
    @GetMapping("/{id}")
    public BookingResponse get(@PathVariable Long id) { return service.get(id); }

    @ApiResponse(responseCode = "201", description = "Booked",
            headers = @Header(name = "Location", description = "The new booking's URI",
                    schema = @Schema(type = "string", format = "uri")),
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = BookingResponse.class)))
    @ApiResponse(responseCode = "400", description = ApiDocs.LEGACY_BAD_REQUEST,
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class),
                    examples = {
                        @ExampleObject(name = "Invalid fields", value = ApiDocs.INVALID_FIELDS),
                        @ExampleObject(name = "Check-out not after check-in",
                                value = ApiDocs.CHECK_OUT_NOT_AFTER_CHECK_IN)
                    }))
    @ApiResponse(responseCode = "404", description = "No cabin with the requested cabinId",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class),
                    examples = @ExampleObject(value = ApiDocs.CABIN_NOT_FOUND)))
    @PostMapping
    public ResponseEntity<BookingResponse> create(@Valid @RequestBody BookingRequest request) {
        BookingResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @ApiResponse(responseCode = "200", description = "Changed",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = BookingResponse.class)))
    @ApiResponse(responseCode = "400", description = ApiDocs.LEGACY_BAD_REQUEST,
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "No booking with this id, or no such cabin",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class)))
    @PutMapping("/{id}")
    public BookingResponse update(@PathVariable Long id, @Valid @RequestBody BookingRequest request) {
        return service.update(id, request);
    }

    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "400", description = ApiDocs.LEGACY_ID_NOT_A_NUMBER)
    @ApiResponse(responseCode = "404", description = "No booking with this id",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class)))
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
