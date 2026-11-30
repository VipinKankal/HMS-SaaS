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
        String serviceCode,
        String bedType,
        String status,
        Instant createdAt,
        Instant updatedAt,
        boolean active,
        String eligibility,
        java.util.Set<String> equipment,
        String notes,
        String wardName,
        String roomNumber,
        String configurationStatus
) {
    public BedResponse withPlacement(String wardName, String roomNumber) {
        return new BedResponse(id, organizationId, branchId, wardId, roomId, bedNumber, serviceCode, bedType, status,
                createdAt, updatedAt, active, eligibility, equipment, notes, wardName, roomNumber, configurationStatus);
    }
}
