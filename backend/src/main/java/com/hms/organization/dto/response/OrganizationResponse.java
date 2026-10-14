package com.hms.organization.dto.response;

import java.time.Instant;
import java.util.UUID;

public record OrganizationResponse(
        UUID id,
        UUID companyId,
        String name,
        String legalName,
        String code,
        String registrationNumber,
        String email,
        String phone,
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
