package com.hms.modules.ipd.dto.response;

import java.time.Instant;
import java.util.UUID;

public record CoveringDoctorAuthorizationResponse(
        UUID id,
        UUID doctorProfileId,
        String doctorName,
        UUID authorizedByUserId,
        String authorizedByName,
        Instant authorizedAt,
        Instant validFrom,
        Instant validUntil,
        Instant revokedAt,
        UUID revokedByUserId,
        String revokedByName,
        String revocationReason,
        boolean effective) { }
