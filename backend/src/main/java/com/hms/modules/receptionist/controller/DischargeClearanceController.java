package com.hms.modules.receptionist.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.receptionist.service.DischargeClearanceService;
import com.hms.modules.receptionist.entity.DischargeClearance;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;
@RestController
@RequestMapping("/api/v1/discharge-clearances/admission/{admissionId}")
public class DischargeClearanceController {

    private final DischargeClearanceService service;

    public DischargeClearanceController(DischargeClearanceService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<List<DischargeClearance>>> listForAdmission(
            @PathVariable UUID admissionId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listForAdmission(admissionId), "Clearances retrieved", requestId));
    }
    @GetMapping("/pending")
    public ResponseEntity<ApiResponse<List<DischargeClearance>>> listPending(
            @PathVariable UUID admissionId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listPending(admissionId), "Pending clearances retrieved", requestId));
    }
    @PostMapping("/clear")
    public ResponseEntity<ApiResponse<DischargeClearance>> clear(
            @PathVariable UUID admissionId,
            @RequestBody Map<String, String> body,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        String type = body.get("clearanceType");
        String notes = body.get("notes");
        return ResponseEntity.ok(ApiResponse.success(
                service.clear(admissionId, type, notes), "Clearance updated", requestId));
    }
    @GetMapping("/complete")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> isComplete(
            @PathVariable UUID admissionId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        boolean complete = service.isAdmissionCleared(admissionId);
        return ResponseEntity.ok(ApiResponse.success(
                Map.of("complete", complete), "Clearance status retrieved", requestId));
    }
}
