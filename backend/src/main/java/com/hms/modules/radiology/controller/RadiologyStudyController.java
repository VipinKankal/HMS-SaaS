package com.hms.modules.radiology.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.radiology.dto.request.RadiologyReportRequest;
import com.hms.modules.radiology.dto.response.RadiologyReportResponse;
import com.hms.modules.radiology.dto.response.RadiologyStudyResponse;
import com.hms.modules.radiology.service.RadiologyReportService;
import com.hms.modules.radiology.service.RadiologyStudyService;
@RestController
@RequestMapping("/api/v1/radiology/studies")
public class RadiologyStudyController {

    private final RadiologyStudyService service;
    private final RadiologyReportService reportService;

    public RadiologyStudyController(RadiologyStudyService service, RadiologyReportService reportService) {
        this.service = service;
        this.reportService = reportService;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<RadiologyStudyResponse>>> list(
            @RequestParam(required = false) UUID orderId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(orderId, status, page, size), "Radiology studies retrieved", requestId));
    }
    @GetMapping("/{studyId}")
    public ResponseEntity<ApiResponse<RadiologyStudyResponse>> get(
            @PathVariable UUID studyId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(studyId), "Radiology study retrieved", requestId));
    }
    @PostMapping("/{studyId}/start")
    public ResponseEntity<ApiResponse<RadiologyStudyResponse>> start(
            @PathVariable UUID studyId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.start(studyId), "Radiology study started", requestId));
    }
    @PostMapping("/{studyId}/complete")
    public ResponseEntity<ApiResponse<RadiologyStudyResponse>> complete(
            @PathVariable UUID studyId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.complete(studyId), "Radiology study completed", requestId));
    }
    @GetMapping("/{studyId}/report")
    public ResponseEntity<ApiResponse<RadiologyReportResponse>> getReport(
            @PathVariable UUID studyId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                reportService.getByStudy(studyId), "Radiology report retrieved", requestId));
    }
    @PostMapping("/{studyId}/report")
    public ResponseEntity<ApiResponse<RadiologyReportResponse>> createReport(
            @PathVariable UUID studyId,
            @Valid @RequestBody RadiologyReportRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                reportService.createPreliminary(studyId, request), "Radiology report created", requestId));
    }
}
