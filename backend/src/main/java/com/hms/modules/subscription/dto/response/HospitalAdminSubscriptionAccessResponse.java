package com.hms.modules.subscription.dto.response;

import java.time.Instant;

public record HospitalAdminSubscriptionAccessResponse(
        boolean activated,
        String status,
        Instant activationRequestedAt
) { }
