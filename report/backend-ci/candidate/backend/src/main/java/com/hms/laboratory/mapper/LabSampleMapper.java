package com.hms.modules.laboratory.mapper;

import com.hms.modules.laboratory.dto.response.LabSampleResponse;
import com.hms.modules.laboratory.entity.LabSample;
public final class LabSampleMapper {

    private LabSampleMapper() { }

    public static LabSampleResponse toResponse(LabSample entity) {
        return new LabSampleResponse(
                entity.getId(),
                entity.getLabOrderId(),
                entity.getSampleTypeId(),
                entity.getBarcode(),
                entity.getStatus(),
                entity.getCollectedAt(),
                entity.getCollectedBy(),
                entity.getReceivedAt(),
                entity.getRejectedAt(),
                entity.getRejectionReason(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}