package com.coworkhub.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Shared infrastructure beans. The business clock is injected wherever "now" is needed
 * (RN-03, RN-06, RN-08) instead of calling LocalDateTime.now(), so tests can fix the time.
 */
@Configuration
public class AppBeansConfig {

    /** Business clock (local time zone). Primary: injected by default. Optional fixed time for demos/tests. */
    @Bean
    @Primary
    public Clock clock(@Value("${app.timezone:America/Bogota}") String timezone,
                       @Value("${app.clock.fixed:}") String fixedDateTime) {
        ZoneId zone = ZoneId.of(timezone);
        if (fixedDateTime != null && !fixedDateTime.isBlank()) {
            return Clock.fixed(LocalDateTime.parse(fixedDateTime).atZone(zone).toInstant(), zone);
        }
        return Clock.system(zone);
    }

    /** UTC clock, used for the timestamp of error bodies and JWT issue/expiry times. */
    @Bean("utcClock")
    public Clock utcClock(@Qualifier("clock") Clock clock) {
        return clock.withZone(ZoneOffset.UTC);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
