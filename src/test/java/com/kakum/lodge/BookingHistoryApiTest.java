package com.kakum.lodge;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

@SpringBootTest
@AutoConfigureMockMvc
@Import(FixedClockConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class BookingHistoryApiTest {

    /** Three nights in Forest Family (1200.00 a night); becomes booking 3. */
    private static final String FRONT_DESK_BOOKING = """
            {"cabinId":3,"checkIn":"2027-01-08","checkOut":"2027-01-11","guests":5,
             "guestName":"Nana Asante","phone":"0277001122"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void recordsAFrontDeskBookingWithItsPrice() throws Exception {
        createFrontDeskBooking();

        mockMvc.perform(get("/api/bookings/3/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].type").value("CREATED"))
                .andExpect(jsonPath("$[0].occurredAt")
                        .value(FixedClockConfiguration.NOW.toString()))
                .andExpect(jsonPath("$[0].booking.guestName").value("Nana Asante"))
                .andExpect(jsonPath("$[0].price.nightlyCharges.length()").value(3))
                .andExpect(jsonPath("$[0].price.total").value(3600.00))
                .andExpect(jsonPath("$[0].idempotencyKey").doesNotExist())
                .andExpect(jsonPath("$[0].reason").doesNotExist());
    }

    @Test
    void recordsACreationChangeAndDeletionInOrder() throws Exception {
        createChangeAndDeleteFrontDeskBooking();

        mockMvc.perform(get("/api/bookings/3/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].type").value(contains("CREATED", "CHANGED", "DELETED")))
                .andExpect(jsonPath("$[1].booking.guestName").value("Nana Asante-Mensah"));
    }

    @Test
    void keepsADeletedBookingsLastStateAndPrice() throws Exception {
        createChangeAndDeleteFrontDeskBooking();

        mockMvc.perform(get("/api/bookings/3")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/bookings/3/history"))
                .andExpect(jsonPath("$[2].booking.guestName").value("Nana Asante-Mensah"))
                .andExpect(jsonPath("$[2].price.total").value(3600.00));
    }

    @Test
    void startsASeedBookingsHistoryAtItsFirstChange() throws Exception {
        mockMvc.perform(put("/api/bookings/1").contentType(MediaType.APPLICATION_JSON)
                        .content(FRONT_DESK_BOOKING))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/bookings/1/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].type").value("CHANGED"));
    }

    @Test
    void returnsAnEmptyHistoryForAnUnchangedSeedBooking() throws Exception {
        mockMvc.perform(get("/api/bookings/1/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void namesTheBookingIdWhenItIsNotANumber() throws Exception {
        mockMvc.perform(get("/api/bookings/abc/history"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.bookingId").value("must be a number"));
    }

    @Test
    void returns404ForABookingThatNeverExisted() throws Exception {
        mockMvc.perform(get("/api/bookings/99/history"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Booking 99 not found"));
    }

    private void createChangeAndDeleteFrontDeskBooking() throws Exception {
        createFrontDeskBooking();
        mockMvc.perform(put("/api/bookings/3").contentType(MediaType.APPLICATION_JSON)
                        .content(FRONT_DESK_BOOKING.replace("Nana Asante", "Nana Asante-Mensah")))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/bookings/3")).andExpect(status().isNoContent());
    }

    private void createFrontDeskBooking() throws Exception {
        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(FRONT_DESK_BOOKING))
                .andExpect(status().isCreated());
    }
}
