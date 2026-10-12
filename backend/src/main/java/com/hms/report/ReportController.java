package com.hms.report;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Reporting and asynchronous export endpoints (§42, §56, §58). Every operation is authenticated,
 * tenant-scoped, permission-guarded and audited by the report services. Export file access is only
 * granted through short-lived signed tokens.
 */
@RestController
@RequestMapping("/api/v1/reports")
public class ReportController {

    private final ReportQueryService queryService;
    private final ReportExportService exportService;

    public ReportController(ReportQueryService queryService, ReportExportService exportService) {
        this.queryService = queryService;
        this.exportService = exportService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ReportDefinitionResponse>>> definitions(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                queryService.listDefinitions(), "Reports retrieved", requestId));
    }

    @GetMapping("/exports")
    public ResponseEntity<ApiResponse<PageResponse<ReportExportResponse>>> listExports(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                exportService.listExports(page, size), "Report exports retrieved", requestId));
    }

    @GetMapping("/exports/{exportId}")
    public ResponseEntity<ApiResponse<ReportExportResponse>> getExport(
            @PathVariable UUID exportId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                exportService.getExport(exportId), "Report export retrieved", requestId));
    }

    @PostMapping("/exports/{exportId}/download")
    public ResponseEntity<ApiResponse<ReportDownloadResponse>> issueDownload(
            @PathVariable UUID exportId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                exportService.issueDownload(exportId), "Report export access granted", requestId));
    }

    @GetMapping("/exports/{exportId}/content")
    public ResponseEntity<byte[]> content(@PathVariable UUID exportId, @RequestParam String token) {
        ReportExportService.ExportContent content = exportService.download(exportId, token);
        String mimeType = content.mimeType() == null || content.mimeType().isBlank()
                ? MediaType.APPLICATION_OCTET_STREAM_VALUE : content.mimeType();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, mimeType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + sanitize(content.fileName()) + "\"")
                .body(content.content());
    }

    @GetMapping("/{code}")
    public ResponseEntity<ApiResponse<ReportPageResponse>> run(
            @PathVariable String code,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Map<String, String> filters,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                queryService.run(code, reportFilters(filters), page, size), "Report retrieved", requestId));
    }

    @PostMapping("/{code}/exports")
    public ResponseEntity<ApiResponse<ReportExportResponse>> requestExport(
            @PathVariable String code,
            @Valid @RequestBody(required = false) ReportExportRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.success(
                exportService.requestExport(code, request), "Report export requested", requestId));
    }

    private static Map<String, String> reportFilters(Map<String, String> filters) {
        if (filters == null || filters.isEmpty()) {
            return Map.of();
        }
        Map<String, String> result = new HashMap<>(filters);
        result.remove("page");
        result.remove("size");
        return result;
    }

    private static String sanitize(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "export";
        }
        return fileName.replaceAll("[\\r\\n\"]", "_");
    }
}
