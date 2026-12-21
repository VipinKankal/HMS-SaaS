package com.hms.modules.laboratory.mapper;

import java.util.List;

import com.hms.modules.laboratory.dto.response.LabOrderItemResponse;
import com.hms.modules.laboratory.dto.response.LabOrderResponse;
import com.hms.modules.laboratory.entity.LabOrder;
import com.hms.modules.laboratory.entity.LabOrderItem;
public final class LabOrderMapper {

    private LabOrderMapper() { }

    public static LabOrderResponse toResponse(LabOrder entity, List<LabOrderItem> items) {
        return toResponse(entity, items, null);
    }

    public static LabOrderResponse toResponse(LabOrder entity, List<LabOrderItem> items, String billingStatus) {
        return toResponse(entity, items, billingStatus, null);
    }

    public static LabOrderResponse toResponse(
            LabOrder entity, List<LabOrderItem> items, String billingStatus, java.util.UUID patientBillId) {
        List<LabOrderItemResponse> itemResponses = items.stream()
                .map(LabOrderItemMapper::toResponse)
                .toList();
        return new LabOrderResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getPatientId(),
                entity.getOpdVisitId(),
                entity.getAdmissionId(),
                entity.getOrderNumber(),
                entity.getOrderedBy(),
                entity.getPriority(),
                entity.getClinicalNotes(),
                entity.getStatus(),
                entity.getOrderedAt(),
                itemResponses,
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                billingStatus,
                patientBillId,
                entity.getDisplayedBookingAt());
    }
}