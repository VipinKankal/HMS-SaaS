package com.hms.modules.document.dto.response;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable document version metadata (§58). Storage keys are deliberately omitted.
 */
public record DocumentVersionResponse(
        UUID id,
        UUID documentId,
        Integer versionNumber,
        String fileName,
        String mimeType,
        Long fileSize,
        String checksum,
        UUID createdBy,
        Instant createdAt
) { }
