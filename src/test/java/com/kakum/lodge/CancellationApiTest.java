package com.kakum.lodge;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Guest cancellation: {@code PUT /api/bookings/{id}/cancellation}. "Today" is 10 December 2026;
 * seeded booking 1 is cabin 2 from 20 to 23 December.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(FixedClockConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CancellationApiTest {

    private static final String REASON = "{\"reason\":\"Change of plans\"}";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void returns201WithTheCancellation() throws Exception {
        cancel(1, REASON)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/bookings/1/cancellation")))
                .andExpect(jsonPath("$.bookingId").value(1))
                .andExpect(jsonPath("$.reason").value("Change of plans"))
                .andExpect(jsonPath("$.cancelledAt").value(FixedClockConfiguration.NOW.toString()));
    }

    @Test
    void takesTheCancelledBookingOffTheActiveList() throws Exception {
        cancel(1, REASON).andExpect(status().isCreated());

        mockMvc.perform(get("/api/bookings/1")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/bookings")).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void recordsTheCancellationWithItsReasonAndPriceInTheHistory() throws Exception {
        cancel(1, REASON).andExpect(status().isCreated());

        mockMvc.perform(get("/api/bookings/1/history"))
                .andExpect(jsonPath("$[0].type").value("CANCELLED"))
                .andExpect(jsonPath("$[0].reason").value("Change of plans"))
                .andExpect(jsonPath("$[0].booking.guestName").value("Efua Sarpong"))
                .andExpect(jsonPath("$[0].price.total").value(2700.00));
    }

    @Test
    void freesTheNightsForAnotherGuest() throws Exception {
        cancel(1, REASON).andExpect(status().isCreated());

        mockMvc.perform(post("/api/cabins/2/bookings").header("Idempotency-Key", "next-guest")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"checkIn":"2026-12-20","checkOut":"2026-12-23","guests":2,
                                 "guestName":"Ama Mensah","phone":"0241234567"}
                                """))
                .andExpect(status().isCreated());
    }

    @Test
    void repeatingTheSameCancellationReturnsTheOriginalWith200() throws Exception {
        cancel(1, REASON).andExpect(status().isCreated());

        cancel(1, REASON)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reason").value("Change of plans"))
                .andExpect(jsonPath("$.cancelledAt").value(FixedClockConfiguration.NOW.toString()));

        mockMvc.perform(get("/api/bookings/1/history")).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void refusesToCancelAgainForADifferentReason() throws Exception {
        cancel(1, REASON).andExpect(status().isCreated());

        cancel(1, "{\"reason\":\"Found a cheaper place\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("different reason")));
    }

    @Test
    void stampsAConflictWithTheLodgeClock() throws Exception {
        cancel(1, REASON).andExpect(status().isCreated());

        cancel(1, "{\"reason\":\"Found a cheaper place\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.timestamp").value(FixedClockConfiguration.NOW.toString()));
    }

    @Test
    void refusesToCancelOnceTheStayHasStarted() throws Exception {
        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"cabinId":3,"checkIn":"2026-12-10","checkOut":"2026-12-12",
                                 "guests":4,"guestName":"Kofi Boateng","phone":"0207654321"}
                                """))
                .andExpect(status().isCreated());

        cancel(3, REASON)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("stay started on 2026-12-10")));
        mockMvc.perform(get("/api/bookings/3")).andExpect(status().isOk());
    }

    @Test
    void returns404ForAnUnknownBooking() throws Exception {
        cancel(99, REASON)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Booking 99 not found"));
    }

    @Test
    void returns404ForABookingTheFrontDeskDeleted() throws Exception {
        mockMvc.perform(delete("/api/bookings/1")).andExpect(status().isNoContent());

        cancel(1, REASON).andExpect(status().isNotFound());
    }

    @Test
    void requiresAReason() throws Exception {
        cancel(1, "{\"reason\":\" \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.reason").value("must not be blank"));
    }

    @Test
    void namesTheBookingIdWhenItIsNotANumber() throws Exception {
        mockMvc.perform(put("/api/bookings/abc/cancellation")
                        .contentType(MediaType.APPLICATION_JSON).content(REASON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.bookingId").value("must be a number"));
    }

    @Test
    void rejectsABodyThatIsNotJson() throws Exception {
        cancel(1, "{\"reason\":")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.body").value("must be a valid JSON object"));
    }

    @Test
    void readsBackACancellation() throws Exception {
        cancel(1, REASON).andExpect(status().isCreated());

        mockMvc.perform(get("/api/bookings/1/cancellation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reason").value("Change of plans"));
    }

    @Test
    void returns404ForTheCancellationOfAnActiveBooking() throws Exception {
        mockMvc.perform(get("/api/bookings/1/cancellation"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Booking 1 has not been cancelled"));
    }

    @Test
    void aRetriedBookingAfterCancellationReplaysWithoutRestoringIt() throws Exception {
        String booking = """
                {"checkIn":"2027-01-08","checkOut":"2027-01-11","guests":2,
                 "guestName":"Ama Mensah","phone":"0241234567"}
                """;
        bookCabin1(booking).andExpect(status().isCreated());
        cancel(3, REASON).andExpect(status().isCreated());

        bookCabin1(booking)
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "true"));
        mockMvc.perform(get("/api/bookings/3")).andExpect(status().isNotFound());
    }

    private ResultActions bookCabin1(String body) throws Exception {
        return mockMvc.perform(post("/api/cabins/1/bookings").header("Idempotency-Key", "k-1")
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions cancel(long bookingId, String body) throws Exception {
        return mockMvc.perform(put("/api/bookings/{id}/cancellation", bookingId)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
