package com.hms.modules.invitation.dto.response;

import java.time.Instant;
import java.util.UUID;

public record HospitalOwnerInvitationResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        String email,
        String roleCode,
        String status,
        Instant expiresAt,
        Instant createdAt,
        Instant acceptedAt,
        Instant revokedAt,
        int resendCount,
        String inviteUrl
) { }
