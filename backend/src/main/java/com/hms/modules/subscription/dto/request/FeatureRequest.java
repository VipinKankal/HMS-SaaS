package com.hms.modules.subscription.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FeatureRequest(
        @NotBlank @Size(max = 100) String code,
        @NotBlank @Size(max = 150) String name,
        @Size(max = 4000) String description,
        @Size(max = 100) String category,
        @Size(max = 30) String status
) { }