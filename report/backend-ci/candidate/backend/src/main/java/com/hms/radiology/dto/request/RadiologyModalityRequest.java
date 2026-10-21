package com.hms.modules.radiology.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record RadiologyModalityRequest(
        @NotBlank(message = "must not be blank")
        @Size(max = 150, message = "must be at most 150 characters")
        String name,

        @NotBlank(message = "must not be blank")
        @Size(max = 100, message = "must be at most 100 characters")
        String code,

        UUID modalityTypeId,

        @Size(max = 100, message = "must be at most 100 characters")
        String aeTitle,

        @Size(max = 255, message = "must be at most 255 characters")
        String location,

        @Size(max = 30, message = "must be at most 30 characters")
        String status
) { }