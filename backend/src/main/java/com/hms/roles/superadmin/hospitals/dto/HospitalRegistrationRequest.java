package com.hms.roles.superadmin.hospitals.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record HospitalRegistrationRequest(
        @NotBlank @Size(max = 250) String hospitalName,
        @NotBlank @Size(max = 30) String hospitalType,
        @Min(1800) @Max(2100) Integer establishedYear,
        @Size(max = 30) String gstin,
        @Size(max = 100) String licenseNumber,
        @NotBlank @Email @Size(max = 255) String officialEmail,
        @NotBlank @Size(max = 30) String contactNumber,
        @Size(max = 255) String website,
        @NotBlank @Size(max = 255) String address,
        @NotBlank @Size(max = 100) String city,
        @NotBlank @Size(max = 100) String state,
        @NotBlank @Size(max = 20) String pinCode,
        @Size(max = 100) String country,
        @NotBlank @Size(max = 200) String ownerName,
        @NotBlank @Email @Size(max = 255) String ownerEmail,
        @Size(max = 30) String ownerMobile,
        @Size(max = 4000) String notes
) { }
