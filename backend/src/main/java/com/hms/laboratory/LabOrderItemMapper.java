package com.hms.laboratory;

final class LabOrderItemMapper {

    private LabOrderItemMapper() { }

    static LabOrderItemResponse toResponse(LabOrderItem entity) {
        return new LabOrderItemResponse(
                entity.getId(),
                entity.getLabOrderId(),
                entity.getLabTestMasterId(),
                entity.getTestCodeSnapshot(),
                entity.getTestNameSnapshot(),
                entity.getPriceSnapshot(),
                entity.getStatus(),
                entity.getPriority(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}