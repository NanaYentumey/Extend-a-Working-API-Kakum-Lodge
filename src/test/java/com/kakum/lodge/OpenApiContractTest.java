package com.kakum.lodge;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps the OpenAPI description honest: every status each operation really returns is documented,
 * and the copy published in {@code docs/openapi.json} matches what the application serves.
 */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiContractTest {

    private static final Path PUBLISHED_DESCRIPTION = Path.of("docs", "openapi.json");

    /** Each operation and the statuses it returns, as the tests of each endpoint show. */
    private static final Map<String, Set<String>> STATUSES = Map.ofEntries(
            Map.entry("post /api/cabins/{cabinId}/bookings",
                    Set.of("201", "400", "404", "409", "422")),
            Map.entry("put /api/bookings/{bookingId}/cancellation",
                    Set.of("200", "201", "400", "404", "409")),
            Map.entry("get /api/bookings/{bookingId}/cancellation", Set.of("200", "400", "404")),
            Map.entry("get /api/bookings/{bookingId}/history", Set.of("200", "400", "404")),
            Map.entry("get /api/bookings", Set.of("200", "400")),
            Map.entry("post /api/bookings", Set.of("201", "400", "404")),
            Map.entry("get /api/bookings/{id}", Set.of("200", "400", "404")),
            Map.entry("put /api/bookings/{id}", Set.of("200", "400", "404")),
            Map.entry("delete /api/bookings/{id}", Set.of("204", "400", "404")),
            Map.entry("get /api/cabins", Set.of("200")),
            Map.entry("post /api/cabins", Set.of("201", "400")),
            Map.entry("get /api/cabins/{id}", Set.of("200", "400", "404")),
            Map.entry("put /api/cabins/{id}", Set.of("200", "400", "404")),
            Map.entry("delete /api/cabins/{id}", Set.of("204", "400", "404")));

    private final JsonMapper json = JsonMapper.shared();

    @Autowired
    private MockMvc mockMvc;

    @Test
    void documentsEveryStatusEachOperationReturns() throws Exception {
        JsonNode paths = served().path("paths");

        STATUSES.forEach((operation, statuses) -> {
            String[] methodAndPath = operation.split(" ");
            JsonNode responses = paths.path(methodAndPath[1]).path(methodAndPath[0])
                    .path("responses");
            assertEquals(new TreeSet<>(statuses), new TreeSet<>(responses.propertyNames()),
                    operation);
        });
    }

    @Test
    void documentsNoOperationsBeyondThoseChecked() throws Exception {
        Set<String> documented = new TreeSet<>();
        served().path("paths").properties().forEach(path -> path.getValue().propertyNames()
                .forEach(method -> documented.add(method + " " + path.getKey())));

        assertEquals(new TreeSet<>(STATUSES.keySet()), documented);
    }

    @Test
    void documentsTheIdempotencyKeyAsARequiredHeader() throws Exception {
        JsonNode key = served().path("paths").path("/api/cabins/{cabinId}/bookings").path("post")
                .path("parameters").valueStream()
                .filter(parameter -> parameter.path("name").asString().equals("Idempotency-Key"))
                .findFirst()
                .orElseThrow();

        assertEquals("header", key.path("in").asString());
        assertTrue(key.path("required").asBoolean());
    }

    @Test
    void documentsTheErrorShape() throws Exception {
        JsonNode apiError = served().path("components").path("schemas").path("ApiError");

        assertEquals(Set.of("timestamp", "status", "error", "message", "fields"),
                Set.copyOf(apiError.path("properties").propertyNames()));
    }

    @Test
    void documentsTheGuestRequestsRequiredTextAsNonEmpty() throws Exception {
        JsonNode schemas = served().path("components").path("schemas");

        assertAll(
                () -> assertEquals(1, minLength(schemas, "CabinBookingRequest", "guestName")),
                () -> assertEquals(1, minLength(schemas, "CabinBookingRequest", "phone")),
                () -> assertEquals(1, minLength(schemas, "CancellationRequest", "reason")));
    }

    @Test
    void thePublishedDescriptionMatchesTheApplication() throws Exception {
        JsonNode published = json.readTree(PUBLISHED_DESCRIPTION);
        JsonNode served = served();

        assertEquals(served.path("paths"), published.path("paths"),
                "docs/openapi.json is out of date: regenerate it from /v3/api-docs");
        assertEquals(served.path("components"), published.path("components"),
                "docs/openapi.json is out of date: regenerate it from /v3/api-docs");
    }

    /** Returns a property's documented minLength, or -1 if none is documented. */
    private static int minLength(JsonNode schemas, String schema, String property) {
        return schemas.path(schema).path("properties").path(property).path("minLength").asInt(-1);
    }

    private JsonNode served() throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs")).andReturn().getResponse()
                .getContentAsString();
        return json.readTree(body);
    }
}
