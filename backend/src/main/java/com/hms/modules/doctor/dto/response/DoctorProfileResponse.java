package com.hms.modules.doctor.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record DoctorProfileResponse(
        UUID id,
        UUID userId,
        String medicalRegistrationNumber,
        String specialization,
        String qualification,
        BigDecimal experienceYears,
        Integer consultationDurationMinutes,
        String bio,
        String status,
        Instant createdAt,
        Instant updatedAt
) {
}