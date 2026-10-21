package com.hms.modules.clinical.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DiagnosisMasterRequest(
        @NotBlank @Size(max = 100) String code,
        @NotBlank @Size(max = 250) String name,
        @Size(max = 30) String status
) { }