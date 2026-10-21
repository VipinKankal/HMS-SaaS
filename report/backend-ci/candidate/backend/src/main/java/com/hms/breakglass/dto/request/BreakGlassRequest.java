package com.hms.modules.breakglass.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Break-glass grant request (spec §72). A reason is mandatory and the requested duration is
 * bounded by the configured minimum/maximum (15-60 minutes by default).
 */
public record BreakGlassRequest(
        @NotBlank @Size(min = 10, max = 1000) String reason,
        @Min(1) Integer ttlMinutes
) {
    @Override public String toString() { return "BreakGlassRequest[redacted]"; }
}