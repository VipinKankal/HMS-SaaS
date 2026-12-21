package com.hms.modules.laboratory.dto.response;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record LabOrderResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        UUID patientId,
        UUID opdVisitId,
        UUID admissionId,
        String orderNumber,
        UUID orderedBy,
        String priority,
        String clinicalNotes,
        String status,
        Instant orderedAt,
        List<LabOrderItemResponse> items,
        Instant createdAt,
        Instant updatedAt,
        String billingStatus,
        UUID patientBillId,
        LocalDateTime displayedBookingAt
) {
    public LabOrderResponse(
            UUID id, UUID organizationId, UUID branchId, UUID patientId, UUID opdVisitId, UUID admissionId,
            String orderNumber, UUID orderedBy, String priority, String clinicalNotes, String status,
            Instant orderedAt, List<LabOrderItemResponse> items, Instant createdAt, Instant updatedAt) {
        this(id, organizationId, branchId, patientId, opdVisitId, admissionId, orderNumber, orderedBy, priority,
                clinicalNotes, status, orderedAt, items, createdAt, updatedAt, null, null, null);
    }

    public LabOrderResponse(
            UUID id, UUID organizationId, UUID branchId, UUID patientId, UUID opdVisitId, UUID admissionId,
            String orderNumber, UUID orderedBy, String priority, String clinicalNotes, String status,
            Instant orderedAt, List<LabOrderItemResponse> items, Instant createdAt, Instant updatedAt,
            String billingStatus) {
        this(id, organizationId, branchId, patientId, opdVisitId, admissionId, orderNumber, orderedBy, priority,
                clinicalNotes, status, orderedAt, items, createdAt, updatedAt, billingStatus, null, null);
    }

    public LabOrderResponse(
            UUID id, UUID organizationId, UUID branchId, UUID patientId, UUID opdVisitId, UUID admissionId,
            String orderNumber, UUID orderedBy, String priority, String clinicalNotes, String status,
            Instant orderedAt, List<LabOrderItemResponse> items, Instant createdAt, Instant updatedAt,
            String billingStatus, UUID patientBillId) {
        this(id, organizationId, branchId, patientId, opdVisitId, admissionId, orderNumber, orderedBy, priority,
                clinicalNotes, status, orderedAt, items, createdAt, updatedAt, billingStatus, patientBillId, null);
    }
}