package com.hms.modules.laboratory.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record LabTestMasterRequest(
        @NotBlank(message = "must not be blank")
        @Size(max = 200, message = "must be at most 200 characters")
        String name,

        @NotBlank(message = "must not be blank")
        @Size(max = 100, message = "must be at most 100 characters")
        String code,

        String description,

        UUID sampleTypeId,

        @PositiveOrZero(message = "must be zero or positive")
        BigDecimal price,

        @PositiveOrZero(message = "must be zero or positive")
        Integer turnaroundMinutes,

        @Size(max = 30, message = "must be at most 30 characters")
        String status
) { }