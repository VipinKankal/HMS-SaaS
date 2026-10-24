package com.hms.modules.staff.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Compact staff row for the branch-scoped directory listing. */
public record StaffSummaryResponse(
        UUID id,
        UUID organizationId,
        String employeeCode,
        String firstName,
        String lastName,
        String email,
        String phone,
        String employmentStatus,
        String accountStatus,
        List<String> roleCodes,
        List<UUID> branchIds,
        Instant createdAt,
        Instant lastLoginAt,
        String invitationStatus,
        String credentialStatus,
        String joiningDate,
        String departmentNames
) {
    public StaffSummaryResponse(UUID id, UUID organizationId, String employeeCode, String firstName,
            String lastName, String email, String phone, String employmentStatus, String accountStatus,
            List<String> roleCodes, List<UUID> branchIds, Instant createdAt, Instant lastLoginAt) {
        this(id, organizationId, employeeCode, firstName, lastName, email, phone, employmentStatus,
                accountStatus, roleCodes, branchIds, createdAt, lastLoginAt, null, null, null, null);
    }
}
