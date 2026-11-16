package com.hms.roles.hospitalowner.monitoring.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.roles.hospitalowner.monitoring.dto.OwnerDoctorMonitoringResponse;
import com.hms.roles.hospitalowner.monitoring.dto.OwnerMonitoringResponse;
import com.hms.roles.hospitalowner.monitoring.service.OwnerMonitoringService;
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
@RestController
@RequestMapping("/api/v1/owner/monitoring")
public class OwnerMonitoringController {

    private final OwnerMonitoringService service;

    public OwnerMonitoringController(OwnerMonitoringService service) {
        this.service = service;
    }
    @GetMapping("/opd-ipd")
    public ResponseEntity<ApiResponse<OwnerMonitoringResponse>> opdIpd(
            @RequestParam(required = false) UUID branchId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getOpdIpd(branchId), "OPD and IPD monitoring loaded", requestId));
    }
    @GetMapping("/doctors")
    public ResponseEntity<ApiResponse<OwnerDoctorMonitoringResponse>> doctors(
            @RequestParam(required = false) UUID branchId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getDoctors(branchId), "Doctor monitoring loaded", requestId));
    }
}
