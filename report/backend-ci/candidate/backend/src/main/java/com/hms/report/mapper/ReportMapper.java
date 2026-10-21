package com.hms.report.mapper;

import com.hms.report.dto.response.ReportDefinitionResponse;
import com.hms.report.dto.response.ReportExportResponse;
import com.hms.report.entity.ReportDefinition;
import com.hms.report.entity.ReportExport;
public final class ReportMapper {

    private ReportMapper() {
    }

    public static ReportDefinitionResponse toResponse(ReportDefinition definition) {
        return new ReportDefinitionResponse(definition.code(), definition.title(),
                definition.module(), definition.columns());
    }

    public static ReportExportResponse toResponse(ReportExport export) {
        return new ReportExportResponse(
                export.getId(),
                export.getReportCode(),
                export.getStatus(),
                export.getRowCount(),
                export.getFileName(),
                export.getMimeType(),
                export.getFileSize(),
                export.getErrorMessage(),
                export.getCreatedAt(),
                export.getUpdatedAt(),
                export.getCompletedAt());
    }
}
