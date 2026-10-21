package com.hms.modules.laboratory.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LabResultValueRequest(
        @NotBlank(message = "must not be blank")
        @Size(max = 200, message = "must be at most 200 characters")
        String parameterName,

        @Size(max = 100, message = "must be at most 100 characters")
        String resultValue,

        @Size(max = 30, message = "must be at most 30 characters")
        String unit,

        @Size(max = 100, message = "must be at most 100 characters")
        String referenceRange,

        @Size(max = 30, message = "must be at most 30 characters")
        String flag
) { }