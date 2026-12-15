package com.hms.modules.ipd.dto.response;

import java.time.Instant;
import java.util.UUID;

public record DischargeResponse(
        UUID id,
        UUID admissionId,
        String dischargeNumber,
        String dischargeType,
        String diagnosisSummary,
        String treatmentSummary,
        String dischargeCondition,
        String instructions,
        String followUpInstructions,
        String status,
        Instant effectiveDischargeAt,
        UUID finalizedBy,
        Instant finalizedAt,
        Instant createdAt,
        Instant updatedAt,
        String finalizedByName,
        String finalizedByRole
) { }
