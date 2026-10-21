package com.hms.modules.ipd.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record BedRequest(
        @NotNull UUID roomId,
        UUID wardId,
        @NotBlank @Size(max = 50) String bedNumber,
        @Size(max = 100) String bedType,
        @Size(max = 30) String status
) { }
