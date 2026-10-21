package com.hms.modules.patientbilling.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PatientChargeResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        UUID patientId,
        UUID serviceId,
        UUID opdVisitId,
        UUID admissionId,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal grossAmount,
        Instant chargeDate,
        String status,
        UUID createdBy,
        Instant createdAt,
        Instant updatedAt
) { }