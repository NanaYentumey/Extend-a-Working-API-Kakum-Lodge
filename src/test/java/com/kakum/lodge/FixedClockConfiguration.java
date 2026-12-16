package com.kakum.lodge;

import com.kakum.lodge.config.ClockConfiguration;
import java.time.Clock;
import java.time.Instant;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Fixes "now" at 10 December 2026, 09:00 in Accra, so date rules and event times are the same on
 * every run. The seeded bookings (20 and 27 December) are then still in the future.
 */
@TestConfiguration
public class FixedClockConfiguration {

    /** The instant every test runs at. */
    public static final Instant NOW = Instant.parse("2026-12-10T09:00:00Z");

    @Bean
    @Primary
    Clock fixedClock() {
        return Clock.fixed(NOW, ClockConfiguration.LODGE_ZONE);
    }
}
