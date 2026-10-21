package com.hms.modules.staff.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Configurable duty shift definition. Times are local wall-clock {@code HH:mm}. The overnight
 * boundary is derived from {@code endTime <= startTime} unless explicitly provided.
 */
public record ShiftDefinitionRequest(
        @NotBlank @Size(max = 50) String code,
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Pattern(regexp = "([01]\\d|2[0-3]):[0-5]\\d") String startTime,
        @NotBlank @Pattern(regexp = "([01]\\d|2[0-3]):[0-5]\\d") String endTime,
        Boolean crossesMidnight
) { }
