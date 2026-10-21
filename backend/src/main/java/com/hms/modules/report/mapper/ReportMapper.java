package com.hms.modules.report.mapper;

import com.hms.modules.report.dto.response.ReportDefinitionResponse;
import com.hms.modules.report.dto.response.ReportExportResponse;
import com.hms.modules.report.entity.ReportDefinition;
import com.hms.modules.report.entity.ReportExport;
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
