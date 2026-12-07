package com.group6.pagetrail.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

/**
 * Domain settings from the "pagetrail:" section of application.yml.
 * Time is measured in "library days": 86400 s in production, 10 s with the demo profile.
 */
@ConfigurationProperties(prefix = "pagetrail")
public record LibraryProperties(
        long secondsPerDay,
        int loanDays,
        int holdDays,
        int maxRenewals,
        BigDecimal finePerDay,
        List<String> corsOrigins,
        boolean seedData) {

    /** Converts library days into real time, e.g. days(14) = 14 days, or 140 s in the demo profile. */
    public Duration days(double libraryDays) {
        return Duration.ofMillis(Math.round(libraryDays * secondsPerDay * 1000));
    }
}
