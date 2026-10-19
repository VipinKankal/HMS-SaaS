package com.hms.receptionist.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.receptionist.service.DischargeClearanceService;
import com.hms.receptionist.entity.DischargeClearance;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;
@io.swagger.v3.oas.annotations.tags.Tag(name = "receptionist")
@RestController
@RequestMapping("/api/v1/discharge-clearances")
public class DischargeClearanceController {

    private final DischargeClearanceService service;

    public DischargeClearanceController(DischargeClearanceService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list For Admission Discharge Clearance", description = "list For Admission Discharge Clearance. Service authorization checks include RECEP_DISCHARGE_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/admission/{admissionId}")
    public ResponseEntity<ApiResponse<List<DischargeClearance>>> listForAdmission(
            @PathVariable UUID admissionId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listForAdmission(admissionId), "Clearances retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Pending Discharge Clearance", description = "list Pending Discharge Clearance. Service authorization checks include RECEP_DISCHARGE_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/admission/{admissionId}/pending")
    public ResponseEntity<ApiResponse<List<DischargeClearance>>> listPending(
            @PathVariable UUID admissionId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listPending(admissionId), "Pending clearances retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "clear Discharge Clearance", description = "clear Discharge Clearance. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/admission/{admissionId}/clear")
    public ResponseEntity<ApiResponse<DischargeClearance>> clear(
            @PathVariable UUID admissionId,
            @RequestBody Map<String, String> body,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        String type = body.get("clearanceType");
        String notes = body.get("notes");
        return ResponseEntity.ok(ApiResponse.success(
                service.clear(admissionId, type, notes), "Clearance updated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "is Complete Discharge Clearance", description = "is Complete Discharge Clearance. Service authorization checks include RECEP_DISCHARGE_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/admission/{admissionId}/complete")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> isComplete(
            @PathVariable UUID admissionId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        boolean complete = service.isAdmissionCleared(admissionId);
        return ResponseEntity.ok(ApiResponse.success(
                Map.of("complete", complete), "Clearance status retrieved", requestId));
    }
}
