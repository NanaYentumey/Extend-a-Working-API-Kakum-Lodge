package com.kakum.lodge;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kakum.lodge.model.NightlyCharge;
import com.kakum.lodge.model.PriceQuote;
import com.kakum.lodge.service.PricingPolicy;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Shows that date-dependent pricing needs only a new {@link PricingPolicy}: with a stand-in
 * seasonal policy registered, the unchanged booking endpoint returns different nightly rates in
 * the same response shape.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({FixedClockConfiguration.class, SeasonalPricingReadinessTest.WeekendPricing.class})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class SeasonalPricingReadinessTest {

    /** Friday 8, Saturday 9 and Sunday 10 January 2027. */
    private static final String BOOKING = """
            {"checkIn":"2027-01-08","checkOut":"2027-01-11","guests":2,
             "guestName":"Ama Mensah","phone":"0241234567"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void aDifferentPricingPolicyChangesTheRatesButNotTheContract() throws Exception {
        mockMvc.perform(post("/api/cabins/1/bookings").header("Idempotency-Key", "seasonal-1")
                        .contentType(MediaType.APPLICATION_JSON).content(BOOKING))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.price.nightlyCharges[0].rate").value(1000.00))
                .andExpect(jsonPath("$.price.nightlyCharges[1].rate").value(1000.00))
                .andExpect(jsonPath("$.price.nightlyCharges[2].rate").value(650.00))
                .andExpect(jsonPath("$.price.total").value(2650.00));
    }

    /** A stand-in for seasonal pricing: Friday and Saturday nights cost 1000.00. */
    @TestConfiguration
    static class WeekendPricing {

        private static final BigDecimal WEEKEND_RATE = new BigDecimal("1000.00");

        @Bean
        @Primary
        PricingPolicy weekendPricing() {
            return (cabin, stay) -> PriceQuote.of(stay.nightDates().stream()
                    .map(night -> new NightlyCharge(night, isWeekendNight(night.getDayOfWeek())
                            ? WEEKEND_RATE : cabin.getNightlyRate()))
                    .toList());
        }

        private static boolean isWeekendNight(DayOfWeek day) {
            return day == DayOfWeek.FRIDAY || day == DayOfWeek.SATURDAY;
        }
    }
}
