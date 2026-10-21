package com.hms.modules.doctor.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record DoctorProfileRequest(
        @NotNull UUID userId,
        @Size(max = 100) String medicalRegistrationNumber,
        @Size(max = 200) String specialization,
        @Size(max = 300) String qualification,
        @DecimalMin(value = "0.0") BigDecimal experienceYears,
        @Positive Integer consultationDurationMinutes,
        String bio,
        @Size(max = 30) String status
) {
}