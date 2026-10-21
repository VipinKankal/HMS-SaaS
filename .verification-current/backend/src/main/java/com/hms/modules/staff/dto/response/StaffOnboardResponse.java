package com.hms.modules.staff.dto.response;

import java.time.Instant;
import java.util.UUID;

/** Result of a smart staff onboarding request. */
public record StaffOnboardResponse(
        UUID staffId,
        UUID organizationId,
        UUID branchId,
        String email,
        String roleCode,
        String employmentStatus,
        String accountStatus,
        UUID invitationId,
        String invitationStatus,
        Instant invitationExpiresAt
) { }
