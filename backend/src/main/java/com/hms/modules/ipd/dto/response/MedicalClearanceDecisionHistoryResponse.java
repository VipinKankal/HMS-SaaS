package com.hms.modules.ipd.dto.response;

import java.time.Instant;
import java.util.UUID;

public record MedicalClearanceDecisionHistoryResponse(
        UUID id,
        String eventType,
        String decision,
        UUID doctorUserId,
        String doctorName,
        String authorizationType,
        Instant decidedAt,
        String remarks,
        UUID coveringAuthorizationId,
        UUID previousDecisionId) { }
