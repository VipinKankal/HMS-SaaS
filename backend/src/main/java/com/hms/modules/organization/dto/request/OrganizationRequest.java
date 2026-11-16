package com.hms.modules.organization.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;


public record OrganizationRequest(
        @NotBlank @Size(max = 250) String name,
        @Size(max = 300) String legalName,
        @Size(max = 50) String code,
        @Size(max = 100) String registrationNumber,
        @NotBlank @Size(max = 255) String email,
        @Size(max = 30) String phone,
        @Size(max = 255) String addressLine1,
        @Size(max = 255) String addressLine2,
        @Size(max = 100) String city,
        @Size(max = 100) String state,
        @Size(max = 100) String country,
        @Size(max = 20) String postalCode,
        @NotBlank @Size(max = 100) String timezone,
        @NotBlank @Size(max = 3) String currencyCode,
        @NotBlank @Size(max = 30) String status,
        @Size(max = 30) String hospitalType,
        Integer establishedYear,
        @Size(max = 30) String gstin,
        @Size(max = 255) String website,
        @Size(max = 200) String ownerName,
        @Size(max = 30) String ownerMobile,
        @Size(max = 4000) String registrationNotes
) {
    public OrganizationRequest(String name, String legalName, String code, String registrationNumber,
            String email, String phone, String addressLine1, String addressLine2, String city, String state,
            String country, String postalCode, String timezone, String currencyCode, String status) {
        this(name, legalName, code, registrationNumber, email, phone, addressLine1, addressLine2, city, state,
                country, postalCode, timezone, currencyCode, status, null, null, null, null, null, null, null);
    }
}
