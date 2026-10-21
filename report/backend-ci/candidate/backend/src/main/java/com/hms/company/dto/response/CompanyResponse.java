package com.hms.modules.company.dto.response;

import java.time.Instant;
import java.util.UUID;

public record CompanyResponse(
        UUID id,
        String name,
        String legalName,
        String code,
        String email,
        String phone,
        String website,
        String addressLine1,
        String addressLine2,
        String city,
        String state,
        String country,
        String postalCode,
        String timezone,
        String currencyCode,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }
