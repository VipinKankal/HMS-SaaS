package com.hms.modules.ipd.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record DischargeRequest(
        @NotBlank @Size(max = 100) String dischargeType,
        @NotBlank @Size(max = 4000) String dischargeReason,
        @NotBlank @Size(max = 200) String handoverReceivedBy,
        @NotBlank @Pattern(regexp = "SELF|SPOUSE|PARENT|CHILD|SIBLING|RELATIVE|FRIEND|OTHER")
        String handoverRelationship,
        @NotBlank @Size(max = 30) String handoverContactNumber,
        String diagnosisSummary,
        String treatmentSummary,
        String dischargeCondition,
        String instructions,
        String followUpInstructions,
        @NotNull Instant effectiveDischargeAt
) { }
