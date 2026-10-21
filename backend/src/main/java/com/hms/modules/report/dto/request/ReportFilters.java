package com.hms.modules.report.dto.request;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.UUID;

/**
 * Safe parsing of client-supplied report filters. Malformed values are ignored (treated as absent)
 * rather than interpreted, and can never widen tenant scope.
 */
final public class ReportFilters {

    private ReportFilters() {
    }

    public static String text(Map<String, String> filters, String key) {
        if (filters == null) {
            return null;
        }
        String value = filters.get(key);
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    public static UUID uuid(Map<String, String> filters, String key) {
        String value = text(filters, key);
        if (value == null) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    public static Instant instant(Map<String, String> filters, String key) {
        String value = text(filters, key);
        if (value == null) {
            return null;
        }
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    public static LocalDate date(Map<String, String> filters, String key) {
        String value = text(filters, key);
        if (value == null) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            return null;
        }
    }
}
