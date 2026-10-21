package com.hms.modules.radiology.mapper;

import com.hms.modules.radiology.dto.request.RadiologyReportRequest;
import com.hms.modules.radiology.dto.response.RadiologyReportResponse;
import com.hms.modules.radiology.entity.RadiologyReport;
public final class RadiologyReportMapper {

    private RadiologyReportMapper() { }

    public static RadiologyReportResponse toResponse(RadiologyReport entity) {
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

    public static void apply(RadiologyReport entity, RadiologyReportRequest request) {
        entity.setFindings(request.findings());
        entity.setImpression(request.impression());
    }
}