package com.hms.modules.radiology.dto.response;

import java.time.Instant;
import java.util.UUID;

public record RadiologyOrderResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        UUID patientId,
        UUID opdVisitId,
        UUID admissionId,
        UUID procedureId,
        UUID orderedBy,
        String accessionNumber,
        String status,
        String priority,
        String clinicalIndication,
        Instant orderedAt,
        Instant createdAt,
        Instant updatedAt,
        String billingStatus
) {
    public RadiologyOrderResponse(
            UUID id, UUID organizationId, UUID branchId, UUID patientId, UUID opdVisitId, UUID admissionId,
            UUID procedureId, UUID orderedBy, String accessionNumber, String status, String priority,
            String clinicalIndication, Instant orderedAt, Instant createdAt, Instant updatedAt) {
        this(id, organizationId, branchId, patientId, opdVisitId, admissionId, procedureId, orderedBy,
                accessionNumber, status, priority, clinicalIndication, orderedAt, createdAt, updatedAt, null);
    }
}