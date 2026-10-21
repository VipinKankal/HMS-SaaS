package com.hms.modules.document.dto.response;

import java.time.Instant;
import java.util.UUID;

/**
 * Document metadata view. Never exposes the raw storage key or file content (§46, §58).
 */
public record DocumentResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        UUID patientId,
        UUID documentTypeId,
        String entityType,
        UUID entityId,
        String title,
        String fileName,
        String mimeType,
        Long fileSize,
        String storageProvider,
        String status,
        String visibility,
        Integer currentVersion,
        String checksum,
        Instant createdAt,
        Instant updatedAt
) {
}
