package com.hms.modules.laboratory.mapper;

import com.hms.modules.laboratory.dto.response.LabReportResponse;
import com.hms.modules.laboratory.entity.LabReport;
public final class LabReportMapper {

    private LabReportMapper() { }

    public static LabReportResponse toResponse(LabReport entity) {
        return toResponse(entity, null);
    }

    public static LabReportResponse toResponse(LabReport entity, String orderedByDoctorName) {
        return new LabReportResponse(
                entity.getId(),
                entity.getLabOrderId(),
                entity.getReportNumber(),
                entity.getStatus(),
                entity.getGeneratedAt(),
                entity.getFinalizedAt(),
                entity.getDocumentId(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                orderedByDoctorName);
    }
}