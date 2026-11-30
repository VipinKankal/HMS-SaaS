package com.hms.modules.laboratory.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SampleTypeRequest(
        @NotBlank(message = "must not be blank")
        @Size(max = 100, message = "must be at most 100 characters")
        String name,

        @Size(max = 50, message = "must be at most 50 characters")
        String code,

        @Size(max = 100, message = "must be at most 100 characters")
        String containerType,

        @Size(max = 500, message = "must be at most 500 characters")
        String description,

        @Size(max = 30, message = "must be at most 30 characters")
        String status
) {
    public SampleTypeRequest(String name, String code, String containerType, String status) {
        this(name, code, containerType, null, status);
    }
}