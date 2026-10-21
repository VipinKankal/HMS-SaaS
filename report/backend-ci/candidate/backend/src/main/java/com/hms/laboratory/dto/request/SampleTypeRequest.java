package com.hms.modules.laboratory.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SampleTypeRequest(
        @NotBlank(message = "must not be blank")
        @Size(max = 100, message = "must be at most 100 characters")
        String name,

        @NotBlank(message = "must not be blank")
        @Size(max = 50, message = "must be at most 50 characters")
        String code,

        @Size(max = 100, message = "must be at most 100 characters")
        String containerType,

        @Size(max = 30, message = "must be at most 30 characters")
        String status
) { }