package com.hms.owner.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.owner.dto.response.OwnerDoctorMonitoringResponse;
import com.hms.owner.dto.response.OwnerMonitoringResponse;
import com.hms.owner.service.OwnerMonitoringService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * FLOW-05 / FLOW-06 view-only operational monitoring for the Hospital Owner.
 * Requires HOSPITAL_OWNER; no clinical workflow actions are exposed.
 */
@io.swagger.v3.oas.annotations.tags.Tag(name = "owner")
@RestController
@RequestMapping("/api/v1/owner/monitoring")
public class OwnerMonitoringController {

    private final OwnerMonitoringService service;

    public OwnerMonitoringController(OwnerMonitoringService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "opd Ipd Owner Monitoring", description = "opd Ipd Owner Monitoring. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/opd-ipd")
    public ResponseEntity<ApiResponse<OwnerMonitoringResponse>> opdIpd(
            @RequestParam(required = false) UUID branchId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getOpdIpd(branchId), "OPD and IPD monitoring loaded", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "doctors Owner Monitoring", description = "doctors Owner Monitoring. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/doctors")
    public ResponseEntity<ApiResponse<OwnerDoctorMonitoringResponse>> doctors(
            @RequestParam(required = false) UUID branchId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getDoctors(branchId), "Doctor monitoring loaded", requestId));
    }
}
