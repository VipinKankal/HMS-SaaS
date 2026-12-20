package com.hms.modules.radiology.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RadiologyOrderCancellationRequest(
        @NotBlank @Size(max = 500) String reason) { }
