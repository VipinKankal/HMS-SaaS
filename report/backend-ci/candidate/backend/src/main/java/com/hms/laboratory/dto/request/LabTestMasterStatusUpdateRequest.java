package com.hms.modules.laboratory.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LabTestMasterStatusUpdateRequest(
        @NotBlank(message = "must not be blank")
        @Size(max = 30, message = "must be at most 30 characters")
        String status
) { }
