package com.kakum.lodge.controller;

import com.kakum.lodge.dto.CabinRequest;
import com.kakum.lodge.dto.CabinResponse;
import com.kakum.lodge.service.CabinService;
import com.kakum.lodge.web.GlobalExceptionHandler.ApiError;
import io.swagger.v3.oas.annotations.headers.Header;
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
@RequestMapping("/api/cabins")
public class CabinController {

    private final CabinService service;

    public CabinController(CabinService service) { this.service = service; }

    @GetMapping
    public List<CabinResponse> list() { return service.list(); }

    @ApiResponse(responseCode = "200", description = "The cabin",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = CabinResponse.class)))
    @ApiResponse(responseCode = "400", description = ApiDocs.LEGACY_ID_NOT_A_NUMBER)
    @ApiResponse(responseCode = "404", description = "No cabin with this id",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class),
                    examples = @ExampleObject(value = ApiDocs.CABIN_NOT_FOUND)))
    @GetMapping("/{id}")
    public CabinResponse get(@PathVariable Long id) { return service.get(id); }

    @ApiResponse(responseCode = "201", description = "Added",
            headers = @Header(name = "Location", description = "The new cabin's URI",
                    schema = @Schema(type = "string", format = "uri")),
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = CabinResponse.class)))
    @ApiResponse(responseCode = "400", description = ApiDocs.LEGACY_BAD_REQUEST,
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class)))
    @PostMapping
    public ResponseEntity<CabinResponse> create(@Valid @RequestBody CabinRequest request) {
        CabinResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @ApiResponse(responseCode = "200", description = "Changed",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = CabinResponse.class)))
    @ApiResponse(responseCode = "400", description = ApiDocs.LEGACY_BAD_REQUEST,
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "No cabin with this id",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class)))
    @PutMapping("/{id}")
    public CabinResponse update(@PathVariable Long id, @Valid @RequestBody CabinRequest request) {
        return service.update(id, request);
    }

    @ApiResponse(responseCode = "204",
            description = "Removed. The cabin's bookings are left in place.")
    @ApiResponse(responseCode = "400", description = ApiDocs.LEGACY_ID_NOT_A_NUMBER)
    @ApiResponse(responseCode = "404", description = "No cabin with this id",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiError.class)))
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
