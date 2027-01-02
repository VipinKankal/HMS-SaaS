package com.hms.modules.laboratory.dto.response;

import java.time.Instant;
import java.util.UUID;

public record LabReportResponse(
        UUID id,
        UUID labOrderId,
        String reportNumber,
        String status,
        Instant generatedAt,
        Instant finalizedAt,
        UUID documentId,
        Instant createdAt,
        Instant updatedAt,
        String orderedByDoctorName
) {
    public LabReportResponse(
            UUID id, UUID labOrderId, String reportNumber, String status,
            Instant generatedAt, Instant finalizedAt, UUID documentId,
            Instant createdAt, Instant updatedAt) {
        this(id, labOrderId, reportNumber, status, generatedAt, finalizedAt,
                documentId, createdAt, updatedAt, null);
    }
}