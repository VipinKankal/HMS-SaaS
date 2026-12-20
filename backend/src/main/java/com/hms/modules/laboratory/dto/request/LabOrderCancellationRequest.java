package com.hms.modules.laboratory.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LabOrderCancellationRequest(
        @NotBlank @Size(max = 500) String reason) { }
