package com.hms.modules.organization.dto.response;

import java.time.Instant;
import java.util.UUID;

public record OrganizationResponse(
        UUID id,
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
        Instant updatedAt,
        String slug,
        String hospitalType,
        Integer establishedYear,
        String gstin,
        String website,
        String ownerName,
        String ownerEmail,
        String ownerMobile,
        String registrationNotes,
        String hospitalUrl,
        String registrationStatus,
        String hospitalSetupStatus
) {
    public OrganizationResponse(UUID id, String name, String legalName, String code,
                                String registrationNumber, String email, String phone, String addressLine1,
                                String addressLine2, String city, String state, String country, String postalCode,
                                String timezone, String currencyCode, String status, Instant createdAt,
                                Instant updatedAt) {
        this(id, name, legalName, code, registrationNumber, email, phone, addressLine1,
                addressLine2, city, state, country, postalCode, timezone, currencyCode, status,
                createdAt, updatedAt, null, null, null, null, null, null, null, null, null, null,
                "COMPLETED", "PENDING_SETUP");
    }
}
