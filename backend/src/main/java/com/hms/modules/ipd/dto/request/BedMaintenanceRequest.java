package com.hms.modules.ipd.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record BedMaintenanceRequest(
        @NotBlank @Pattern(regexp = "AVAILABLE|MAINTENANCE") String status,
        @NotBlank @Size(max = 500) String reason
) {
}
