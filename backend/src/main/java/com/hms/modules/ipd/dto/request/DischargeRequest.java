package com.hms.modules.ipd.dto.request;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record DischargeRequest(
        @Size(max = 100) String dischargeType,
        String diagnosisSummary,
        String treatmentSummary,
        String dischargeCondition,
        String instructions,
        String followUpInstructions,
        @NotNull Instant effectiveDischargeAt
) { }
