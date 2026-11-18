package com.hms.modules.customoptions.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BranchCustomOptionRequest(
        @NotBlank @Size(max = 100) String fieldKey,
        @NotBlank @Size(max = 255) String optionValue) { }
