package com.hms.laboratory;

import java.util.List;

final class LabResultMapper {

    private LabResultMapper() { }

    static LabResultResponse toResponse(LabResult entity, List<LabResultValue> values) {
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