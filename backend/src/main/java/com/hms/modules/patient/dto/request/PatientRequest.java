package com.hms.modules.patient.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record PatientRequest(
        @NotBlank @Size(max = 100) @Pattern(regexp = "[\\p{L}\\p{M} .'-]+") String firstName,
        @Size(max = 100) @Pattern(regexp = "[\\p{L}\\p{M} .'-]*") String middleName,
        @NotBlank @Size(max = 100) @Pattern(regexp = "[\\p{L}\\p{M} .'-]+") String lastName,
        @PastOrPresent LocalDate dateOfBirth,
        UUID genderId,
        UUID bloodGroupId,
        @Size(max = 50) @Pattern(regexp = "(?i)(Single|Married|Divorced|Widowed)") String maritalStatus,
        @Size(max = 150) String occupation,
        @Pattern(regexp = "(?i)(STANDARD|EMERGENCY)") String registrationMode,
        @Size(max = 25) String mobileNumber,
        @Size(max = 5) String phoneCountryCode
) {
    public PatientRequest(
            String firstName,
            String middleName,
            String lastName,
            LocalDate dateOfBirth,
            UUID genderId,
            UUID bloodGroupId,
            String maritalStatus,
            String occupation
    ) {
        this(firstName, middleName, lastName, dateOfBirth, genderId, bloodGroupId, maritalStatus, occupation,
                null, null, null);
    }

    public PatientRequest(
            String firstName,
            String middleName,
            String lastName,
            LocalDate dateOfBirth,
            UUID genderId,
            UUID bloodGroupId,
            String maritalStatus,
            String occupation,
            String registrationMode
    ) {
        this(firstName, middleName, lastName, dateOfBirth, genderId, bloodGroupId, maritalStatus, occupation,
                registrationMode, null, null);
    }
}
