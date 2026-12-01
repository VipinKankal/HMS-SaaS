package com.hms.modules.ipd.dto.response;

import java.time.Instant;
import java.util.UUID;

public record DischargeClearanceResponse(
        String clearanceType,
        String status,
        UUID decidedBy,
        Instant decidedAt,
        String reason,
        String doctorName,
        String authorizationType
) {
    public DischargeClearanceResponse(
            String clearanceType, String status, UUID decidedBy, Instant decidedAt, String reason) {
        this(clearanceType, status, decidedBy, decidedAt, reason, null, null);
    }
}
