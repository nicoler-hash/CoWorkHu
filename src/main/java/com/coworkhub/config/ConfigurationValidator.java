package com.coworkhub.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Fails fast at startup when a critical configuration value is missing or invalid. */
@Component
public class ConfigurationValidator {

    private final String jwtSecret;
    private final long jwtExpirationMinutes;
    private final String timezone;
    private final String fixedClock;

    public ConfigurationValidator(@Value("${app.jwt.secret}") String jwtSecret,
                                  @Value("${app.jwt.expiration-minutes:60}") long jwtExpirationMinutes,
                                  @Value("${app.timezone:America/Bogota}") String timezone,
                                  @Value("${app.clock.fixed:}") String fixedClock) {
        this.jwtSecret = jwtSecret;
        this.jwtExpirationMinutes = jwtExpirationMinutes;
        this.timezone = timezone;
        this.fixedClock = fixedClock;
    }

    @PostConstruct
    void validate() {
        if (jwtSecret == null || jwtSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("app.jwt.secret must have at least 32 characters (HS256)");
        }
        if (jwtExpirationMinutes <= 0) {
            throw new IllegalStateException("app.jwt.expiration-minutes must be positive");
        }
        try {
            ZoneId.of(timezone);
            if (fixedClock != null && !fixedClock.isBlank()) {
                LocalDateTime.parse(fixedClock);
            }
        } catch (DateTimeException ex) {
            throw new IllegalStateException("Invalid app.timezone or app.clock.fixed: " + ex.getMessage(), ex);
        }
    }
}
