package com.hms.modules.organization.dto.response;

import java.time.Instant;
import java.util.UUID;

public record HospitalSettingResponse(
        UUID id,
        UUID organizationId,
        String hospitalName,
        String legalName,
        String logoUrl,
        String defaultLanguage,
        String timezone,
        String currencyCode,
        String dateFormat,
        String timeFormat,
        Instant createdAt,
        Instant updatedAt
) { }
