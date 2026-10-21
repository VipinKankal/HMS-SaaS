package com.hms.ipd.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record BedAssignmentRequest(
        @NotNull UUID bedId,
        @Size(max = 500) String reason
) { }
