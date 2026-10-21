package com.hms.modules.staff.dto.response;

import java.time.Instant;
import java.util.UUID;

/** Administrative view of a staff invitation. Raw tokens are never exposed. */
public record StaffInvitationResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        UUID userId,
        String email,
        String roleCode,
        UUID departmentId,
        String status,
        int resendCount,
        Instant expiresAt,
        Instant lastSentAt,
        Instant acceptedAt,
        Instant revokedAt,
        Instant createdAt,
        Instant updatedAt
) { }
