package com.kakum.lodge.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Supplies the clock used for "today" and for event times, so tests can fix it. */
@Configuration
public class ClockConfiguration {

    /** Kakum Lodge is in Ghana, so "today" means today in Accra. */
    public static final ZoneId LODGE_ZONE = ZoneId.of("Africa/Accra");

    /** Returns the system clock in the lodge's time zone. */
    @Bean
    public Clock clock() {
        return Clock.system(LODGE_ZONE);
    }
}
