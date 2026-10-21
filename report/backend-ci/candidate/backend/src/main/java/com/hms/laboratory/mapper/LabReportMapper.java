package com.hms.laboratory.mapper;

import com.hms.laboratory.dto.response.LabReportResponse;
import com.hms.laboratory.entity.LabReport;
public final class LabReportMapper {

    private LabReportMapper() { }

    public static LabReportResponse toResponse(LabReport entity) {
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