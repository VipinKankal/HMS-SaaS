package com.hms.modules.ipd.controller;


import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
import java.util.List;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.ipd.dto.response.DischargeResponse;
import com.hms.modules.ipd.dto.response.PendingDischargeClearanceResponse;
import com.hms.modules.ipd.service.DischargeService;
@RestController
@RequestMapping("/api/v1/discharges")
public class DischargeController {

    private final DischargeService service;
    private final com.hms.common.idempotency.IdempotencyService idempotency;

    public DischargeController(
            DischargeService service,
            com.hms.common.idempotency.IdempotencyService idempotency) {
        this.service = service;
        this.idempotency = idempotency;
    }
    @PostMapping("/{dischargeId}/finalize")
    public ResponseEntity<ApiResponse<DischargeResponse>> finalize(
            @PathVariable UUID dischargeId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                idempotency.execute(
                        "discharge-finalize:" + dischargeId,
                        "DISCHARGE_FINALIZE:" + dischargeId,
                        "IPD_DISCHARGE",
                        dischargeId,
                        DischargeResponse.class,
                        () -> service.finalize(dischargeId)),
                "Discharge finalized", requestId));
    }

    @GetMapping("/clearances/{clearanceType}/pending")
    public ResponseEntity<ApiResponse<List<PendingDischargeClearanceResponse>>> pendingClearances(
            @PathVariable String clearanceType,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.pendingClearances(clearanceType), "Pending clearances retrieved", requestId));
    }

    @GetMapping("/medical-clearances/pending")
    public ResponseEntity<ApiResponse<List<PendingDischargeClearanceResponse>>> pendingMedicalClearances(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.pendingClearances("MEDICAL"), "Pending medical clearances retrieved", requestId));
    }
}
