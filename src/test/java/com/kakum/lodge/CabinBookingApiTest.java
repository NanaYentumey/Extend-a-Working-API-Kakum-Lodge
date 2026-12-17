package com.kakum.lodge;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * The book-a-cabin contract: {@code POST /api/cabins/{cabinId}/bookings}. "Today" is fixed at
 * 10 December 2026 by {@link FixedClockConfiguration}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(FixedClockConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CabinBookingApiTest {

    /** Three nights; Canopy (cabin 1) sleeps 2 at 650.00 a night. */
    private static final String BOOKING = """
            {"checkIn":"2027-01-08","checkOut":"2027-01-11","guests":2,
             "guestName":"Ama Mensah","phone":"0241234567"}
            """;

    private static final String KEY = "6f1d2c1e-7b0a-4a39-9a51-3c2b8f0e4d11";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void returns201WithTheNewBookingsLocation() throws Exception {
        book(1, KEY, BOOKING)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/bookings/3")))
                .andExpect(header().doesNotExist("Idempotent-Replayed"))
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.cabinId").value(1))
                .andExpect(jsonPath("$.bookedAt").value(FixedClockConfiguration.NOW.toString()));
    }

    @Test
    void pricesEachNightAtTheCabinsRate() throws Exception {
        book(1, KEY, BOOKING)
                .andExpect(jsonPath("$.nights").value(3))
                .andExpect(jsonPath("$.price.nightlyCharges.length()").value(3))
                .andExpect(jsonPath("$.price.nightlyCharges[0].date").value("2027-01-08"))
                .andExpect(jsonPath("$.price.nightlyCharges[0].rate").value(650.00))
                .andExpect(jsonPath("$.price.total").value(1950.00));
    }

    @Test
    void showsTheNewBookingToTheFrontDesk() throws Exception {
        book(1, KEY, BOOKING).andExpect(status().isCreated());

        mockMvc.perform(get("/api/bookings/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.guestName").value("Ama Mensah"));
    }

    @Test
    void aRetryWithTheSameKeyReplaysTheOriginalResponse() throws Exception {
        MvcResult first = book(1, KEY, BOOKING).andExpect(status().isCreated()).andReturn();

        book(1, KEY, BOOKING)
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andExpect(header().string("Location", first.getResponse().getHeader("Location")))
                .andExpect(content().json(first.getResponse().getContentAsString(), true));
    }

    @Test
    void aRetryWithTheSameKeyCreatesNoSecondBooking() throws Exception {
        book(1, KEY, BOOKING).andExpect(status().isCreated());

        book(1, KEY, BOOKING).andExpect(status().isCreated());

        mockMvc.perform(get("/api/bookings"))
                .andExpect(jsonPath("$.length()").value(3));
        mockMvc.perform(get("/api/bookings/3/history"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].idempotencyKey").value(KEY));
    }

    @Test
    void refusesAKeyReusedForADifferentRequest() throws Exception {
        book(1, KEY, BOOKING).andExpect(status().isCreated());

        book(1, KEY, BOOKING.replace("2027-01-11", "2027-01-12"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.message", containsString("already used")));

        mockMvc.perform(get("/api/bookings")).andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void refusesAKeyReusedForAnotherCabin() throws Exception {
        book(1, KEY, BOOKING).andExpect(status().isCreated());

        book(2, KEY, BOOKING).andExpect(status().isUnprocessableContent());
    }

    @Test
    void refusesDatesThatOverlapAnExistingBookingWithoutNamingItsGuest() throws Exception {
        book(2, KEY, bookingFor("2026-12-21", "2026-12-24"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value("Cabin 2 is already booked from 2026-12-20 to 2026-12-23"))
                .andExpect(content().string(not(containsString("Efua"))));
    }

    @Test
    void refusesANewKeyForDatesThisGuestAlreadyBooked() throws Exception {
        book(1, KEY, BOOKING).andExpect(status().isCreated());

        book(1, "a-different-key", BOOKING).andExpect(status().isConflict());

        mockMvc.perform(get("/api/bookings")).andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void acceptsCheckingInOnTheDayTheLastGuestChecksOut() throws Exception {
        book(2, KEY, bookingFor("2026-12-23", "2026-12-25"))
                .andExpect(status().isCreated());
    }

    @Test
    void aFailedAttemptDoesNotUseUpItsKey() throws Exception {
        book(1, KEY, BOOKING.replace("\"guests\":2", "\"guests\":3"))
                .andExpect(status().isBadRequest());

        book(1, KEY, BOOKING).andExpect(status().isCreated());
    }

    @Test
    void returns404ForAnUnknownCabin() throws Exception {
        book(99, KEY, BOOKING)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Cabin 99 not found"));
    }

    @Test
    void stampsAnErrorWithTheLodgeClock() throws Exception {
        book(99, KEY, BOOKING)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.timestamp").value(FixedClockConfiguration.NOW.toString()));
    }

    @Test
    void requiresAnIdempotencyKey() throws Exception {
        book(1, null, BOOKING)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields['Idempotency-Key']").value("must not be blank"));
    }

    @Test
    void rejectsABlankIdempotencyKey() throws Exception {
        book(1, "   ", BOOKING)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields['Idempotency-Key']").value("must not be blank"));
    }

    @Test
    void rejectsAnIdempotencyKeyLongerThan255Characters() throws Exception {
        book(1, "k".repeat(256), BOOKING)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields['Idempotency-Key']")
                        .value("size must be at most 255 characters"));
    }

    @Test
    void reportsEveryInvalidFieldByName() throws Exception {
        book(1, KEY, "{\"guests\":0,\"guestName\":\"\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid request"))
                .andExpect(jsonPath("$.fields.checkIn").exists())
                .andExpect(jsonPath("$.fields.checkOut").exists())
                .andExpect(jsonPath("$.fields.guests").exists())
                .andExpect(jsonPath("$.fields.guestName").exists())
                .andExpect(jsonPath("$.fields.phone").exists());
    }

    @Test
    void reportsOnlyTheMissingFieldWhenCheckOutIsAbsent() throws Exception {
        book(1, KEY, BOOKING.replace("\"checkOut\":\"2027-01-11\",", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.length()").value(1))
                .andExpect(jsonPath("$.fields.checkOut").value("must not be null"));
    }

    @Test
    void rejectsACheckOutThatIsNotAfterCheckIn() throws Exception {
        book(1, KEY, BOOKING.replace("2027-01-11", "2027-01-08"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.checkOut").value("must be after checkIn"));
    }

    @Test
    void acceptsAStayOfThirtyNights() throws Exception {
        book(1, KEY, bookingFor("2027-01-08", "2027-02-07"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nights").value(30));
    }

    @Test
    void rejectsAStayLongerThanThirtyNights() throws Exception {
        book(1, KEY, bookingFor("2027-01-08", "2027-02-08"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.checkOut").value("a stay can be at most 30 nights"));
    }

    @Test
    void rejectsAStaySoLongItsNightCountWouldOverflowAnInt() throws Exception {
        String farFuture = LocalDate.parse("2027-01-08").plusDays((1L << 32) + 3).toString();

        book(1, KEY, BOOKING.replace("2027-01-11", farFuture))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.checkOut").value("a stay can be at most 30 nights"));
    }

    @Test
    void rejectsMoreGuestsThanTheCabinSleeps() throws Exception {
        book(1, KEY, BOOKING.replace("\"guests\":2", "\"guests\":3"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.guests").value("Cabin 1 sleeps at most 2"));
    }

    @Test
    void rejectsACheckInBeforeToday() throws Exception {
        book(1, KEY, BOOKING.replace("2027-01-08", "2026-12-09"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.checkIn").value("must be today or later"));
    }

    @Test
    void acceptsACheckInToday() throws Exception {
        book(1, KEY, bookingFor("2026-12-10", "2026-12-12"))
                .andExpect(status().isCreated());
    }

    @Test
    void namesTheFieldWhenADateCannotBeRead() throws Exception {
        book(1, KEY, BOOKING.replace("2027-01-08", "2027-02-30"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.checkIn")
                        .value("must be a real date written as yyyy-MM-dd"));
    }

    @Test
    void namesTheFieldWhenANumberIsGivenAsText() throws Exception {
        book(1, KEY, BOOKING.replace("\"guests\":2", "\"guests\":\"two\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.guests").value("has a value this field cannot take"));
    }

    @Test
    void namesTheFieldWhenANumberIsTooLargeForIt() throws Exception {
        book(1, KEY, BOOKING.replace("\"guests\":2", "\"guests\":99999999999"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.guests").value("has a value this field cannot take"));
    }

    @Test
    void namesTheCabinIdWhenItIsNotANumber() throws Exception {
        mockMvc.perform(post("/api/cabins/abc/bookings").header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(BOOKING))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.cabinId").value("must be a number"));
    }

    @Test
    void rejectsAMissingBody() throws Exception {
        mockMvc.perform(post("/api/cabins/1/bookings").header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.body").value("must be a valid JSON object"));
    }

    @Test
    void rejectsABodyThatIsNotJson() throws Exception {
        book(1, KEY, "{\"checkIn\":")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fields.body").value("must be a valid JSON object"));
    }

    /** Returns {@link #BOOKING} with other dates. */
    private static String bookingFor(String checkIn, String checkOut) {
        return BOOKING.replace("2027-01-08", checkIn).replace("2027-01-11", checkOut);
    }

    private ResultActions book(long cabinId, String key, String body) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/cabins/{cabinId}/bookings", cabinId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
        if (key != null) {
            request.header("Idempotency-Key", key);
        }
        return mockMvc.perform(request);
    }
}
