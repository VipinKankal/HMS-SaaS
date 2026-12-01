package com.hms.modules.ipd.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MedicalClearanceReviewRequest(
        @NotBlank @Size(max = 500) String remarks) { }
