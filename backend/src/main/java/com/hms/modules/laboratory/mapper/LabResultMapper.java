package com.hms.modules.laboratory.mapper;

import java.util.List;

import com.hms.modules.laboratory.dto.response.LabResultResponse;
import com.hms.modules.laboratory.dto.response.LabResultValueResponse;
import com.hms.modules.laboratory.entity.LabResult;
import com.hms.modules.laboratory.entity.LabResultValue;
public final class LabResultMapper {

    private LabResultMapper() { }

    public static LabResultResponse toResponse(LabResult entity, List<LabResultValue> values) {
        List<LabResultValueResponse> valueResponses = values.stream()
                .map(LabResultValueMapper::toResponse)
                .toList();
        return new LabResultResponse(
                entity.getId(),
                entity.getLabOrderItemId(),
                entity.getStatus(),
                entity.getResultSummary(),
                entity.getEnteredBy(),
                entity.getEnteredAt(),
                entity.getVerifiedBy(),
                entity.getVerifiedAt(),
                entity.getFinalizedBy(),
                entity.getFinalizedAt(),
                entity.getAmendedAt(),
                valueResponses,
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}