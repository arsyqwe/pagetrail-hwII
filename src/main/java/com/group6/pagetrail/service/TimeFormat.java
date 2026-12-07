package com.group6.pagetrail.service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

final class TimeFormat {
    private static final DateTimeFormatter F =
            DateTimeFormatter.ofPattern("dd MMM HH:mm:ss", Locale.ENGLISH).withZone(ZoneId.of("Europe/Istanbul"));

    static String fmt(Object instant) {
        if (instant == null) return "-";
        if (instant instanceof Instant i) return F.format(i);
        try { return F.format(Instant.parse(instant.toString())); } catch (Exception e) { return instant.toString(); }
    }

    private TimeFormat() { }
}
