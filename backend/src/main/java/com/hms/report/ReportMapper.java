package com.hms.report;

final class ReportMapper {

    private ReportMapper() {
    }

    static ReportDefinitionResponse toResponse(ReportDefinition definition) {
        return new ReportDefinitionResponse(definition.code(), definition.title(),
                definition.module(), definition.columns());
    }

    static ReportExportResponse toResponse(ReportExport export) {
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
