package com.hms.modules.ipd.dto.response;

import java.time.Instant;
import java.util.UUID;

public record BedTransferHistoryResponse(
        BedPlacement oldBed,
        BedPlacement newBed,
        Instant transferredAt,
        String reason,
        UUID performedByUserId,
        String performedByName
) {
    public record BedPlacement(UUID id, UUID assignmentId, String wardName, String roomNumber, String bedNumber) { }
}
