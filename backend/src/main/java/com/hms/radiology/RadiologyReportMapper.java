package com.hms.radiology;

final class RadiologyReportMapper {

    private RadiologyReportMapper() { }

    static RadiologyReportResponse toResponse(RadiologyReport entity) {
        return new RadiologyReportResponse(
                entity.getId(),
                entity.getRadiologyStudyId(),
                entity.getRadiologistId(),
                entity.getReportNumber(),
                entity.getFindings(),
                entity.getImpression(),
                entity.getStatus(),
                entity.getPreliminaryAt(),
                entity.getFinalizedAt(),
                entity.getAmendedAt(),
                entity.getDocumentId(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(RadiologyReport entity, RadiologyReportRequest request) {
        entity.setFindings(request.findings());
        entity.setImpression(request.impression());
    }
}