package com.hms.modules.radiology.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.radiology.dto.request.RadiologyReportRequest;
import com.hms.modules.radiology.dto.response.RadiologyReportResponse;
import com.hms.modules.radiology.service.RadiologyReportService;
@RestController
@RequestMapping("/api/v1/radiology/reports/{reportId}")
public class RadiologyReportController {

    private final RadiologyReportService service;

    public RadiologyReportController(RadiologyReportService service) {
        this.service = service;
    }
    @PutMapping
    public ResponseEntity<ApiResponse<RadiologyReportResponse>> update(
            @PathVariable UUID reportId,
            @Valid @RequestBody RadiologyReportRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(reportId, request), "Radiology report updated", requestId));
    }
    @PostMapping("/finalize")
    public ResponseEntity<ApiResponse<RadiologyReportResponse>> finalize(
            @PathVariable UUID reportId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.finalize(reportId), "Radiology report finalized", requestId));
    }
    @PostMapping("/amend")
    public ResponseEntity<ApiResponse<RadiologyReportResponse>> amend(
            @PathVariable UUID reportId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.amend(reportId), "Radiology report amended", requestId));
    }
}
