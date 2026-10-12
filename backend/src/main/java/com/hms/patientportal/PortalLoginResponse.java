package com.hms.patientportal;

import java.time.Instant;
import java.util.UUID;

public record PortalLoginResponse(
        String token,
        Instant expiresAt,
        UUID accountId,
        UUID patientId
) {
}