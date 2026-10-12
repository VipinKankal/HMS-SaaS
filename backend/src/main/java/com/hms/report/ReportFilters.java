package com.hms.report;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.UUID;

/**
 * Safe parsing of client-supplied report filters. Malformed values are ignored (treated as absent)
 * rather than interpreted, and can never widen tenant scope.
 */
final class ReportFilters {

    private ReportFilters() {
    }

    static String text(Map<String, String> filters, String key) {
        if (filters == null) {
            return null;
        }
        String value = filters.get(key);
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    static UUID uuid(Map<String, String> filters, String key) {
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

    static LocalDate date(Map<String, String> filters, String key) {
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
