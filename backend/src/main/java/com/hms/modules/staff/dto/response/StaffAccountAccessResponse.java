package com.hms.modules.staff.dto.response;

import java.time.Instant;
import java.util.UUID;

/** Login-access security status; never exposes passwords, MFA secrets or tokens. */
public record StaffAccountAccessResponse(
        UUID staffId,
        String employmentStatus,
        String accountStatus,
        boolean locked,
        boolean mfaEnabled,
        int activeSessions,
        Instant lastLoginAt,
        Instant updatedAt
) { }
