package com.hms.modules.ipd.dto.response;

import java.time.Instant;
import java.util.UUID;

public record AdmissionDoctorResponse(
        UUID id,
        UUID admissionId,
        UUID doctorId,
        String roleType,
        Boolean isPrimary,
        Instant assignedAt,
        Instant removedAt,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }
