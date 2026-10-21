package com.hms.modules.patient.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PatientVitalResponse(
        UUID id,
        UUID patientId,
        UUID opdVisitId,
        UUID admissionId,
        UUID recordedBy,
        Instant recordedAt,
        BigDecimal temperature,
        Integer pulseRate,
        Integer respiratoryRate,
        Integer systolicBp,
        Integer diastolicBp,
        BigDecimal spo2,
        BigDecimal weight,
        BigDecimal height,
        String notes,
        Instant createdAt
) { }
