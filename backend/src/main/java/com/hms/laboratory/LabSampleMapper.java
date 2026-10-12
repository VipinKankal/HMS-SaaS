package com.hms.laboratory;

final class LabSampleMapper {

    private LabSampleMapper() { }

    static LabSampleResponse toResponse(LabSample entity) {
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