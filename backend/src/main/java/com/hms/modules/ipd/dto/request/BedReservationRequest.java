package com.hms.modules.ipd.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record BedReservationRequest(
        @NotBlank @Pattern(regexp = "AVAILABLE|RESERVED") String status,
        @NotBlank @Size(max = 500) String reason
) {}
