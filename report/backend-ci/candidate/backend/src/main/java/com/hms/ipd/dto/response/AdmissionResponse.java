package com.hms.modules.ipd.dto.response;

import java.time.Instant;
import java.util.UUID;

public record AdmissionResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        UUID patientId,
        UUID admissionTypeId,
        String admissionNumber,
        UUID admittingDoctorId,
        Instant admittedAt,
        Instant dischargeAt,
        String status,
        String reason,
        Instant createdAt,
        Instant updatedAt
) { }
