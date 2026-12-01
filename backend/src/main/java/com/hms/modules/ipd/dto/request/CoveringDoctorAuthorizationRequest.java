package com.hms.modules.ipd.dto.request;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

public record CoveringDoctorAuthorizationRequest(
        @NotNull UUID doctorProfileId,
        @NotNull Instant validFrom,
        @NotNull Instant validUntil) { }
