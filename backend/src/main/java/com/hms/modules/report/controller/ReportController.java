package com.hms.modules.report.controller;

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

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.report.dto.request.ReportExportRequest;
import com.hms.modules.report.dto.response.ReportDefinitionResponse;
import com.hms.modules.report.dto.response.ReportDownloadResponse;
import com.hms.modules.report.dto.response.ReportExportResponse;
import com.hms.modules.report.dto.response.ReportPageResponse;
import com.hms.modules.report.provider.ReportRegistry;
import com.hms.modules.report.service.ReportExportService;
import com.hms.modules.report.service.ReportQueryService;
/**
 * Reporting and asynchronous export endpoints (§42, §56, §58). Every operation is authenticated,
 * tenant-scoped, permission-guarded and audited by the report services. Export file access is only
 * granted through short-lived signed tokens.
 */
@io.swagger.v3.oas.annotations.tags.Tag(name = "Reports")
@RestController
@RequestMapping("/api/v1/reports")
public class ReportController {

    private final ReportQueryService queryService;
    private final ReportExportService exportService;

    public ReportController(ReportQueryService queryService, ReportExportService exportService) {
        this.queryService = queryService;
        this.exportService = exportService;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "definitions Report", description = "definitions Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<List<ReportDefinitionResponse>>> definitions(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                queryService.listDefinitions(), "Reports retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Exports Report", description = "list Exports Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/exports")
    public ResponseEntity<ApiResponse<PageResponse<ReportExportResponse>>> listExports(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                exportService.listExports(page, size), "Report exports retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Export Report", description = "get Export Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/exports/{exportId}")
    public ResponseEntity<ApiResponse<ReportExportResponse>> getExport(
            @PathVariable UUID exportId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                exportService.getExport(exportId), "Report export retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "issue Download Report", description = "issue Download Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/exports/{exportId}/download")
    public ResponseEntity<ApiResponse<ReportDownloadResponse>> issueDownload(
            @PathVariable UUID exportId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                exportService.issueDownload(exportId), "Report export access granted", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "content Report", description = "content Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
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
    @io.swagger.v3.oas.annotations.Operation(summary = "run Report", description = "run Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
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
    @io.swagger.v3.oas.annotations.Operation(summary = "request Export Report", description = "request Export Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{code}/exports")
    public ResponseEntity<ApiResponse<ReportExportResponse>> requestExport(
            @PathVariable String code,
            @Valid @RequestBody(required = false) ReportExportRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.success(
                exportService.requestExport(code, request), "Report export requested", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "opd Report", description = "opd Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/opd")
    public ResponseEntity<ApiResponse<ReportPageResponse>> opd(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Map<String, String> filters,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return run(ReportRegistry.OPD_VISIT_REGISTER, page, size, filters, requestId);
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "appointments Report", description = "appointments Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/appointments")
    public ResponseEntity<ApiResponse<ReportPageResponse>> appointments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Map<String, String> filters,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return run(ReportRegistry.APPOINTMENT_REGISTER, page, size, filters, requestId);
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "patients Report", description = "patients Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/patients")
    public ResponseEntity<ApiResponse<ReportPageResponse>> patients(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Map<String, String> filters,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return run(ReportRegistry.PATIENT_REGISTER, page, size, filters, requestId);
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "ipd Report", description = "ipd Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/ipd")
    public ResponseEntity<ApiResponse<ReportPageResponse>> ipd(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Map<String, String> filters,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return run(ReportRegistry.ADMISSION_REGISTER, page, size, filters, requestId);
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "occupancy Report", description = "occupancy Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/occupancy")
    public ResponseEntity<ApiResponse<ReportPageResponse>> occupancy(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Map<String, String> filters,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return run(ReportRegistry.OCCUPANCY_REGISTER, page, size, filters, requestId);
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "laboratory Report", description = "laboratory Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/laboratory")
    public ResponseEntity<ApiResponse<ReportPageResponse>> laboratory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Map<String, String> filters,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return run(ReportRegistry.LAB_ORDER_REGISTER, page, size, filters, requestId);
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "radiology Report", description = "radiology Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/radiology")
    public ResponseEntity<ApiResponse<ReportPageResponse>> radiology(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Map<String, String> filters,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return run(ReportRegistry.RADIOLOGY_REGISTER, page, size, filters, requestId);
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "patient Billing Report", description = "patient Billing Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/patient-billing")
    public ResponseEntity<ApiResponse<ReportPageResponse>> patientBilling(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Map<String, String> filters,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return run(ReportRegistry.PATIENT_BILLING_REGISTER, page, size, filters, requestId);
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "payments Report", description = "payments Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/payments")
    public ResponseEntity<ApiResponse<ReportPageResponse>> payments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Map<String, String> filters,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return run(ReportRegistry.PAYMENT_REGISTER, page, size, filters, requestId);
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "outstanding Report", description = "outstanding Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/outstanding")
    public ResponseEntity<ApiResponse<ReportPageResponse>> outstanding(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Map<String, String> filters,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return run(ReportRegistry.OUTSTANDING_REGISTER, page, size, filters, requestId);
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "refunds Report", description = "refunds Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/refunds")
    public ResponseEntity<ApiResponse<ReportPageResponse>> refunds(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Map<String, String> filters,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return run(ReportRegistry.REFUND_REGISTER, page, size, filters, requestId);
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
