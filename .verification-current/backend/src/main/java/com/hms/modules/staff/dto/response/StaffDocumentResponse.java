package com.hms.modules.staff.dto.response;

import java.time.Instant;
import java.util.UUID;

/** Staff document metadata. Storage keys and paths are never exposed. */
public record StaffDocumentResponse(
        UUID metadataId,
        UUID documentId,
        UUID staffId,
        UUID branchId,
        String category,
        String title,
        String fileName,
        String mimeType,
        Long fileSize,
        String verificationStatus,
        Instant verifiedAt,
        Instant expiresAt,
        boolean expired,
        boolean expiringSoon,
        Instant createdAt,
        Instant updatedAt
) { }
