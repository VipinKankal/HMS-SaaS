package com.hms.modules.master.dto.response;

import java.time.Instant;
import java.util.UUID;

public record DepartmentResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        String name,
        String code,
        String description,
        String status,
        Instant createdAt,
        Instant updatedAt,
        long activeDoctorCount,
        long inactiveDoctorCount
) {
    public DepartmentResponse(
            UUID id,
            UUID organizationId,
            UUID branchId,
            String name,
            String code,
            String description,
            String status,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(id, organizationId, branchId, name, code, description, status, createdAt, updatedAt, 0, 0);
    }

    public DepartmentResponse {
        activeDoctorCount = Math.max(0, activeDoctorCount);
        inactiveDoctorCount = Math.max(0, inactiveDoctorCount);
    }
}
