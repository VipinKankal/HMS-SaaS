package com.hms.ipd;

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
