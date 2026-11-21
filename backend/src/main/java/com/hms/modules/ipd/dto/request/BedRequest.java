package com.hms.modules.ipd.dto.request;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record BedRequest(
        UUID roomId,
        UUID wardId,
        @NotBlank @Size(max = 50) @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9 _/-]*") String bedNumber,
        @NotBlank @Size(max = 100) @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9 _/-]*") String bedType,
        @Size(max = 30) String status,
        @Size(max = 30) String eligibility,
        @Size(max = 20) Set<@NotBlank @Size(max = 50) String> equipment,
        @Size(max = 2000) String notes,
        Boolean active,
        Instant expectedUpdatedAt,
        Boolean customBedType
) {
    public BedRequest {
        bedNumber = bedNumber == null ? null : bedNumber.trim();
        notes = notes == null ? null : notes.trim();
        customBedType = Boolean.TRUE.equals(customBedType);
    }
    @AssertTrue(message = "Ward is required for direct Ward placement")
    public boolean isPlacementValid() { return wardId != null || roomId != null; }
    @Override public String toString() { return "BedRequest[inventory metadata redacted]"; }
    public BedRequest(UUID roomId, UUID wardId, String bedNumber, String bedType, String status,
                      String eligibility, Set<String> equipment, String notes, Boolean active,
                      Instant expectedUpdatedAt) {
        this(roomId, wardId, bedNumber, bedType, status, eligibility, equipment, notes, active,
                expectedUpdatedAt, false);
    }
    public BedRequest(UUID roomId, UUID wardId, String bedNumber, String bedType, String status) {
        this(roomId, wardId, bedNumber, bedType, status, "ANY", Set.of(), null, true, null, false);
    }
}
