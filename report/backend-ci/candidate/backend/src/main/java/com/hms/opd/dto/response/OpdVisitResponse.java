package com.hms.modules.opd.dto.response;

import java.time.Instant;
import java.util.UUID;

public record OpdVisitResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        UUID patientId,
        UUID doctorId,
        UUID departmentId,
        UUID appointmentId,
        UUID visitTypeId,
        String visitNumber,
        String status,
        Instant checkInAt,
        Instant consultationStartedAt,
        Instant completedAt,
        Instant createdAt,
        Instant updatedAt
) { }