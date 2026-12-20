package com.hms.modules.ipd.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record BedAssignmentRequest(
        @NotNull UUID bedId,
        @Size(max = 500) String reason,
        String paymentChoice
) {
    public BedAssignmentRequest(UUID bedId, String reason) {
        this(bedId, reason, "PAY_LATER");
    }
}
