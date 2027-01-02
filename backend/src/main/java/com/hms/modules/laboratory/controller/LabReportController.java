package com.hms.modules.laboratory.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.document.dto.response.DocumentDownloadResponse;
import com.hms.modules.laboratory.dto.response.LabReportResponse;
import com.hms.modules.laboratory.service.LabReportService;
@RestController
@RequestMapping({"/api/v1/lab-reports", "/api/v1/lab"})
public class LabReportController {

    private final LabReportService service;

    public LabReportController(LabReportService service) {
        this.service = service;
    }
    @GetMapping({"/order/{labOrderId}", "/orders/{labOrderId}/report"})
    public ResponseEntity<ApiResponse<LabReportResponse>> getByOrder(
            @PathVariable UUID labOrderId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getByOrder(labOrderId), "Lab report retrieved", requestId));
    }
    @GetMapping("/order/{labOrderId}/print")
    public ResponseEntity<ApiResponse<DocumentDownloadResponse>> printByOrder(
            @PathVariable UUID labOrderId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.issuePrintDownload(labOrderId), "Lab report print access granted", requestId));
    }
    @PostMapping({"/order/{labOrderId}/generate", "/orders/{labOrderId}/report/generate"})
    public ResponseEntity<ApiResponse<LabReportResponse>> generate(
            @PathVariable UUID labOrderId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.generate(labOrderId), "Lab report generated", requestId));
    }
    @PostMapping("/reports/{reportId}/finalize")
    public ResponseEntity<ApiResponse<LabReportResponse>> finalizeReport(
            @PathVariable UUID reportId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.finalize(reportId), "Lab report finalized", requestId));
    }
    @PostMapping("/reports/{reportId}/amend")
    public ResponseEntity<ApiResponse<LabReportResponse>> amendReport(
            @PathVariable UUID reportId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.amend(reportId), "Lab report amended", requestId));
    }
}
