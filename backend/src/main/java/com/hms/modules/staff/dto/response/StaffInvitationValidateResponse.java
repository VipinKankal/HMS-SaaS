package com.hms.modules.staff.dto.response;

import java.time.Instant;
import java.util.UUID;

/** Token validation result rendered by the invitation acceptance screen. */
public record StaffInvitationValidateResponse(
        UUID organizationId,
        String organizationName,
        UUID branchId,
        String branchName,
        String email,
        String roleCode,
        String status,
        Instant expiresAt,
        boolean valid
) { }
