package com.hms.modules.patient.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record PatientRequest(
        @Size(max = 100) String firstName,
        @Size(max = 100) @Pattern(regexp = "[\\p{L}\\p{M} .'-]*") String middleName,
        @Size(max = 100) String lastName,
        LocalDate dateOfBirth,
        UUID genderId,
        UUID bloodGroupId,
        @Size(max = 50) @Pattern(regexp = "(?i)(Single|Married|Divorced|Widowed|Unknown|Not provided)") String maritalStatus,
        @Size(max = 150) String occupation,
        @NotNull @Pattern(regexp = "(?i)(STANDARD|EMERGENCY)") String registrationMode,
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
