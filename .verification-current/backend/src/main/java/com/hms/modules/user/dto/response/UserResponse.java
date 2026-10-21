package com.hms.modules.user.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record UserResponse(
        UUID id,
        UUID organizationId,
        String employeeCode,
        String firstName,
        String middleName,
        String lastName,
        String email,
        String phone,
        String status,
        List<UserRoleSummary> roles,
        List<UserBranchSummary> branches,
        Instant lastLoginAt,
        Instant createdAt,
        Instant updatedAt,
        String accountStatus
) { }
