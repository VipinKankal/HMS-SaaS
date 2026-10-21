package com.hms.modules.patient.dto.request;

import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PatientVitalRequest(
        UUID opdVisitId,
        UUID admissionId,
        Instant recordedAt,
        BigDecimal temperature,
        Integer pulseRate,
        Integer respiratoryRate,
        Integer systolicBp,
        Integer diastolicBp,
        BigDecimal spo2,
        BigDecimal weight,
        BigDecimal height,
        @Size(max = 2000) String notes
) { }
