package com.hms.roles.hospitaladmin.dashboard.dto;

import java.util.List;
import java.util.UUID;

/** Branch-scoped hospital-admin dashboard aggregates. */
public record HospitalAdminDashboardResponse(
        UUID organizationId,
        List<UUID> branchIds,
        long totalStaff,
        long activeStaff,
        long activeLoginAccounts,
        long pendingActivationAccounts,
        long suspendedAccounts,
        long disabledAccounts,
        long pendingInvitations,
        long pendingDocumentVerifications,
        long incompleteOnboarding,
        List<ShiftDistribution> shiftDistribution,
        List<RecentActivity> recentActivity,
        long inactiveStaff,
        long expiredInvitations,
        long failedInvitations,
        List<RoleDistribution> roleDistribution
) {
    public record ShiftDistribution(String shiftCode, String shiftName, long count) { }

    public record RecentActivity(UUID auditId, String action, String module, UUID entityId,
                                 String actorUserId, String branchId, String createdAt) { }

    public record RoleDistribution(String roleCode, long count) { }
}
