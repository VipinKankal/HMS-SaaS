package com.hms.modules.ipd.dto.request;

import jakarta.validation.constraints.*;
import java.util.Set;
import java.util.UUID;

public record BulkBedRequest(
        @NotNull UUID wardId,
        @NotNull UUID roomId,
        @NotBlank @Size(max = 30) @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9 _/-]*") String prefix,
        @NotNull @Min(1) Integer startingNumber,
        @NotNull @Min(1) @Max(25) Integer count,
        @NotBlank @Size(max = 100) String bedType,
        @Size(max = 30) String status,
        @Size(max = 20) Set<@NotBlank @Size(max = 50) String> equipment,
        @Size(max = 2000) String notes
) {
    public BulkBedRequest {
        prefix = prefix == null ? null : prefix.trim();
        notes = notes == null ? null : notes.trim();
    }
    @Override public String toString() { return "BulkBedRequest[inventory metadata redacted]"; }
}
