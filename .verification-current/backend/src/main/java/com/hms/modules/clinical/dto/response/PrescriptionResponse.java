package com.hms.modules.clinical.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PrescriptionResponse(
        UUID id,
        UUID patientId,
        UUID opdVisitId,
        UUID doctorId,
        String prescriptionNumber,
        String status,
        String notes,
        Instant prescribedAt,
        Instant createdAt,
        Instant updatedAt,
        List<PrescriptionItemResponse> items
) { }