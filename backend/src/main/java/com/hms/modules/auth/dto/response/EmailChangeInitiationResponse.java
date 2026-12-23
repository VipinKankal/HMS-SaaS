package com.hms.modules.auth.dto.response;

import java.time.Instant;

public record EmailChangeInitiationResponse(String requestedEmail, Instant expiresAt) { }
