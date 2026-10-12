package com.hms.laboratory;

final class LabReportMapper {

    private LabReportMapper() { }

    static LabReportResponse toResponse(LabReport entity) {
        return new LabReportResponse(
                entity.getId(),
                entity.getLabOrderId(),
                entity.getReportNumber(),
                entity.getStatus(),
                entity.getGeneratedAt(),
                entity.getFinalizedAt(),
                entity.getDocumentId(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}