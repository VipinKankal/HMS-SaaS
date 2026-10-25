package com.hms.modules.ipd.dto.response;

import java.time.Instant;
import java.util.UUID;

public record BedResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        UUID wardId,
        UUID roomId,
        String bedNumber,
        String bedType,
        String status,
        Instant createdAt,
        Instant updatedAt,
        boolean active,
        String eligibility,
        java.util.Set<String> equipment,
        String notes,
        String wardName,
        String roomNumber
) {
    public BedResponse withPlacement(String wardName, String roomNumber) {
        return new BedResponse(id, organizationId, branchId, wardId, roomId, bedNumber, bedType, status,
                createdAt, updatedAt, active, eligibility, equipment, notes, wardName, roomNumber);
    }
}
