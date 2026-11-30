package com.hms.modules.ipd.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ConfigurationStatusRequest(
        @NotBlank @Pattern(regexp = "ACTIVE|INACTIVE|ARCHIVED") String status,
        @NotBlank @Size(max = 500) String reason
) {
}
