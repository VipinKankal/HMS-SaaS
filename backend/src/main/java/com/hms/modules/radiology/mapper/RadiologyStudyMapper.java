package com.hms.modules.radiology.mapper;

import com.hms.modules.radiology.dto.response.RadiologyStudyResponse;
import com.hms.modules.radiology.entity.RadiologyStudy;
public final class RadiologyStudyMapper {

    private RadiologyStudyMapper() { }

    public static RadiologyStudyResponse toResponse(RadiologyStudy entity) {
        return new RadiologyStudyResponse(
                entity.getId(),
                entity.getRadiologyOrderId(),
                entity.getModalityId(),
                entity.getStudyInstanceUid(),
                entity.getSeriesInstanceUid(),
                entity.getSopInstanceUid(),
                entity.getAccessionNumber(),
                entity.getPerformedAt(),
                entity.getStatus(),
                entity.getTechnicianUserId(),
                entity.getCompletedAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}