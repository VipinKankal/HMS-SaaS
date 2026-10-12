package com.hms.radiology;

final class RadiologyStudyMapper {

    private RadiologyStudyMapper() { }

    static RadiologyStudyResponse toResponse(RadiologyStudy entity) {
        return new RadiologyStudyResponse(
                entity.getId(),
                entity.getRadiologyOrderId(),
                entity.getModalityId(),
                entity.getPerformedAt(),
                entity.getStatus(),
                entity.getTechnicianUserId(),
                entity.getCompletedAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}