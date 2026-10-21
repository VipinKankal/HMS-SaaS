package com.hms.modules.radiology.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RadiologyProcedureCategoryRequest(
        @NotBlank(message = "must not be blank")
        @Size(max = 150, message = "must be at most 150 characters")
        String name,

        @NotBlank(message = "must not be blank")
        @Size(max = 100, message = "must be at most 100 characters")
        String code,

        @Size(max = 500, message = "must be at most 500 characters")
        String description,

        @Size(max = 30, message = "must be at most 30 characters")
        String status
) { }