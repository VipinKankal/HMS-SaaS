package com.hms.modules.laboratory.mapper;

import com.hms.modules.laboratory.dto.response.LabOrderItemResponse;
import com.hms.modules.laboratory.entity.LabOrderItem;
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
                entity.getPricingVersionId(),
                entity.getStatus(),
                entity.getPriority(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
