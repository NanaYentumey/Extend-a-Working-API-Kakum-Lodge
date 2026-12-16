package com.kakum.lodge;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Pins behaviour of the existing endpoints that the shipped tests leave open.
 *
 * <p>The front desk relies on these endpoints as they are. Every test here also passes against
 * the untouched starter, so any change the booking feature makes to them turns a test red.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class LegacyContractTest {

    /** Overlaps the seeded booking of cabin 2 (2026-12-20 to 2026-12-23). */
    private static final String OVERLAPPING_BOOKING = """
            {"cabinId":2,"checkIn":"2026-12-21","checkOut":"2026-12-22","guests":2,
             "guestName":"Kofi Boateng","phone":"0207654321"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void postStillAcceptsDatesThatOverlapAnotherBooking() throws Exception {
        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(OVERLAPPING_BOOKING))
                .andExpect(status().isCreated());
    }

    @Test
    void putStillAcceptsDatesThatOverlapAnotherBooking() throws Exception {
        mockMvc.perform(put("/api/bookings/2").contentType(MediaType.APPLICATION_JSON)
                        .content(OVERLAPPING_BOOKING))
                .andExpect(status().isOk());
    }

    /*
     * MockMvc does not render Spring Boot's error page, so Spring's default 400 shows here as an
     * empty body; a running server sends Boot's {timestamp, status, error, path}. A non-empty
     * body here would mean the API's own error handler had taken over these endpoints.
     */
    @Test
    void postWithMalformedJsonStillGetsSpringsDefault400() throws Exception {
        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cabinId\":"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""));
    }

    @Test
    void postWithAnImpossibleDateStillGetsSpringsDefault400() throws Exception {
        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(OVERLAPPING_BOOKING.replace("2026-12-22", "2026-02-30")))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""));
    }

    @Test
    void anIdThatIsNotANumberStillGetsSpringsDefault400() throws Exception {
        mockMvc.perform(get("/api/bookings/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""));
    }

    @Test
    void aCabinFilterThatIsNotANumberStillGetsSpringsDefault400() throws Exception {
        mockMvc.perform(get("/api/bookings").param("cabinId", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""));
    }

    @Test
    void updatingAnUnknownBookingStillReturns404() throws Exception {
        mockMvc.perform(put("/api/bookings/99").contentType(MediaType.APPLICATION_JSON)
                        .content(OVERLAPPING_BOOKING))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Booking 99 not found"));
    }

    @Test
    void deletingAnUnknownBookingStillReturns404() throws Exception {
        mockMvc.perform(delete("/api/bookings/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Booking 99 not found"));
    }

    @Test
    void postStillAcceptsAStayOfAnyLength() throws Exception {
        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(OVERLAPPING_BOOKING.replace("2026-12-21", "2027-01-01")
                                .replace("2026-12-22", "9999-12-31")))
                .andExpect(status().isCreated());
    }

    @Test
    void postStillAcceptsAStaySoLongItsNightCountOverflowsAnInt() throws Exception {
        String farFuture = LocalDate.parse("2027-01-01").plusDays(1L << 31).toString();

        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(OVERLAPPING_BOOKING.replace("2026-12-21", "2027-01-01")
                                .replace("2026-12-22", farFuture)))
                .andExpect(status().isCreated());
    }

    @Test
    void fetchingACabinStillReturnsIt() throws Exception {
        mockMvc.perform(get("/api/cabins/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Riverside"))
                .andExpect(jsonPath("$.sleeps").value(4))
                .andExpect(jsonPath("$.nightlyRate").value(900.00));
    }

    @Test
    void deletingACabinStillLeavesItsBookingsInPlace() throws Exception {
        mockMvc.perform(delete("/api/cabins/2")).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/bookings").param("cabinId", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }
}
