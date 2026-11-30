package com.hms.modules.laboratory.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LabTestMasterStatusUpdateRequest(
        @NotBlank(message = "must not be blank")
        @Size(max = 30, message = "must be at most 30 characters")
        String status,
        @NotBlank(message = "reason is required")
        @Size(max = 500, message = "reason must be at most 500 characters")
        String reason
) { }
