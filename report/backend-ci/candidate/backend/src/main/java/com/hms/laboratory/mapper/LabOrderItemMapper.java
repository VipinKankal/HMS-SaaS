package com.hms.laboratory.mapper;

import com.hms.laboratory.dto.response.LabOrderItemResponse;
import com.hms.laboratory.entity.LabOrderItem;
public final class LabOrderItemMapper {

    private LabOrderItemMapper() { }

    public static LabOrderItemResponse toResponse(LabOrderItem entity) {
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