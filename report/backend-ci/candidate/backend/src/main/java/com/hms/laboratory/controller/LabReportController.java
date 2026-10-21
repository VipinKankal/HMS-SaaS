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
import com.hms.modules.laboratory.dto.response.LabReportResponse;
import com.hms.modules.laboratory.service.LabReportService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Laboratory")
@RestController
@RequestMapping({"/api/v1/lab-reports", "/api/v1/lab"})
public class LabReportController {

    private final LabReportService service;

    public LabReportController(LabReportService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get By Order Lab Report", description = "get By Order Lab Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping({"/order/{labOrderId}", "/orders/{labOrderId}/report"})
    public ResponseEntity<ApiResponse<LabReportResponse>> getByOrder(
            @PathVariable UUID labOrderId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getByOrder(labOrderId), "Lab report retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "generate Lab Report", description = "generate Lab Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping({"/order/{labOrderId}/generate", "/orders/{labOrderId}/report/generate"})
    public ResponseEntity<ApiResponse<LabReportResponse>> generate(
            @PathVariable UUID labOrderId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.generate(labOrderId), "Lab report generated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "finalize Report Lab Report", description = "finalize Report Lab Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/reports/{reportId}/finalize")
    public ResponseEntity<ApiResponse<LabReportResponse>> finalizeReport(
            @PathVariable UUID reportId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.finalize(reportId), "Lab report finalized", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "amend Report Lab Report", description = "amend Report Lab Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/reports/{reportId}/amend")
    public ResponseEntity<ApiResponse<LabReportResponse>> amendReport(
            @PathVariable UUID reportId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.amend(reportId), "Lab report amended", requestId));
    }
}
