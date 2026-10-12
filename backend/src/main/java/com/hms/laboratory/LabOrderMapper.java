package com.hms.laboratory;

import java.util.List;

final class LabOrderMapper {

    private LabOrderMapper() { }

    static LabOrderResponse toResponse(LabOrder entity, List<LabOrderItem> items) {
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
                entity.getUpdatedAt());
    }
}