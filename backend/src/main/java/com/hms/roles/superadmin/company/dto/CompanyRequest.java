package com.hms.roles.superadmin.company.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CompanyRequest(
        @NotBlank @Size(max = 200) String name,
        @Size(max = 250) String legalName,
        @NotBlank @Size(max = 50) String code,
        @NotBlank @Size(max = 255) String email,
        @Size(max = 30) String phone,
        @Size(max = 255) String website,
        @Size(max = 255) String addressLine1,
        @Size(max = 255) String addressLine2,
        @Size(max = 100) String city,
        @Size(max = 100) String state,
        @Size(max = 100) String country,
        @Size(max = 20) String postalCode,
        @NotBlank @Size(max = 100) String timezone,
        @NotBlank @Size(max = 3) String currencyCode,
        @NotBlank @Size(max = 30) String status
) { }
