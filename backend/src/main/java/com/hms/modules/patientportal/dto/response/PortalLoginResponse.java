package com.hms.modules.patientportal.dto.response;

import java.time.Instant;
import java.util.UUID;

public record PortalLoginResponse(
        String token,
        Instant expiresAt,
        UUID accountId,
        UUID patientId
) {
}