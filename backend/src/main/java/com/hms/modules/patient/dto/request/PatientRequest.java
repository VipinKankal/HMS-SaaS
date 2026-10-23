package com.hms.modules.patient.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record PatientRequest(
        @NotBlank @Size(max = 100) String firstName,
        @Size(max = 100) String middleName,
        @NotBlank @Size(max = 100) String lastName,
        LocalDate dateOfBirth,
        UUID genderId,
        UUID bloodGroupId,
        @Size(max = 50) String maritalStatus,
        @Size(max = 150) String occupation
) { }
