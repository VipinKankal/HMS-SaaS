package com.hms.modules.staff.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Onboarding checklist state. Derived checkpoints are computed from authoritative records. */
public record StaffChecklistResponse(
        UUID staffId,
        UUID organizationId,
        UUID branchId,
        int completionPercent,
        List<Checkpoint> checkpoints,
        Instant updatedAt
) {
    public record Checkpoint(String key, String label, boolean completed, boolean derived, Instant completedAt) { }
}
