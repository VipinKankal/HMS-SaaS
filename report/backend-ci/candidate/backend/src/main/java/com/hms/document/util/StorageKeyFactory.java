package com.hms.modules.document.util;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.UUID;

/**
 * Generates opaque, server-owned object-storage keys (§58). A client can never choose
 * the key, preventing path traversal and cross-tenant collisions.
 */
@Component
public class StorageKeyFactory {

    public String newKey(UUID organizationId, String fileName) {
        Instant now = Instant.now();
        int year = now.atZone(ZoneOffset.UTC).getYear();
        int month = now.atZone(ZoneOffset.UTC).getMonthValue();
        String scope = organizationId == null ? "global" : organizationId.toString();
        return "org/" + scope + "/" + year + "/" + String.format("%02d", month)
                + "/" + UUID.randomUUID() + "-" + sanitize(fileName);
    }

    private static String sanitize(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "file";
        }
        String base = fileName.replaceAll(".*[\\\\/]", "");
        String cleaned = base.replaceAll("[^A-Za-z0-9._-]", "_").toLowerCase(Locale.ROOT);
        return cleaned.length() > 80 ? cleaned.substring(cleaned.length() - 80) : cleaned;
    }
}
