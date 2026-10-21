package com.hms.modules.document.dto.response;

import java.time.Instant;
import java.util.UUID;

/**
 * Short-lived, controlled access grant for a document version (§58).
 */
public record DocumentDownloadResponse(
        UUID documentId,
        Integer versionNumber,
        String fileName,
        String mimeType,
        Long fileSize,
        String checksum,
        String downloadUrl,
        Instant expiresAt
) {
}
