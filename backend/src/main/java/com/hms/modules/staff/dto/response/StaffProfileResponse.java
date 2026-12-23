package com.hms.modules.staff.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** 360° staff profile including employment/account separation, scope, documents and onboarding. */
public record StaffProfileResponse(
        UUID id,
        UUID organizationId,
        String employeeCode,
        String firstName,
        String middleName,
        String lastName,
        String email,
        String pendingEmail,
        String phone,
        String employmentStatus,
        String accountStatus,
        boolean accountLocked,
        Instant lastLoginAt,
        String doctorLevel,
        List<UserRoleView> roles,
        List<BranchView> branches,
        List<DepartmentView> departments,
        DocumentSummary documents,
        OnboardingSummary onboarding,
        Instant createdAt,
        Instant updatedAt
) {
    public record UserRoleView(UUID roleId, String code, String name) { }

    public record BranchView(UUID branchId, String code, String name) { }

    public record DepartmentView(UUID departmentId, String code, String name) { }

    public record DocumentSummary(long total, long verified, long pendingVerification, long expired) { }

    public record OnboardingSummary(int completionPercent, List<Checkpoint> checkpoints) { }

    public record Checkpoint(String key, String label, boolean completed, boolean derived) { }
}
