package com.hms.modules.branch.dto.response;

import java.time.Instant;
import java.util.UUID;

public record BranchResponse(
        UUID id,
        UUID organizationId,
        String name,
        String code,
        String registrationNumber,
        String phone,
        String email,
        String addressLine1,
        String addressLine2,
        String city,
        String state,
        String country,
        String postalCode,
        String timezone,
        String status,
        Instant createdAt,
        Instant updatedAt,
        boolean mainBranch,
        String setupStatus
) {
    public BranchResponse(UUID id, UUID organizationId, String name, String code, String registrationNumber,
            String phone, String email, String addressLine1, String addressLine2, String city, String state,
            String country, String postalCode, String timezone, String status, Instant createdAt, Instant updatedAt) {
        this(id, organizationId, name, code, registrationNumber, phone, email, addressLine1, addressLine2, city,
                state, country, postalCode, timezone, status, createdAt, updatedAt, false,
                com.hms.modules.branch.entity.Branch.SETUP_PENDING);
    }
}
