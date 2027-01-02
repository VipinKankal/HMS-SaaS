package com.hms.modules.laboratory.mapper;

import com.hms.modules.laboratory.dto.response.LabOrderItemResponse;
import com.hms.modules.laboratory.entity.LabOrderItem;
public final class LabOrderItemMapper {

    private LabOrderItemMapper() { }

    public static LabOrderItemResponse toResponse(LabOrderItem entity) {
        return toResponse(entity, true);
    }

    public static LabOrderItemResponse toResponse(LabOrderItem entity, boolean includePricing) {
        return new LabOrderItemResponse(
                entity.getId(),
                entity.getLabOrderId(),
                entity.getLabTestMasterId(),
                entity.getTestCodeSnapshot(),
                entity.getTestNameSnapshot(),
                includePricing ? entity.getPriceSnapshot() : null,
                includePricing ? entity.getPricingVersionId() : null,
                entity.getStatus(),
                entity.getPriority(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
