package com.hms.modules.laboratory.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.hms.common.response.ApiResponse;
import com.hms.modules.laboratory.service.LabOrderBillingService;
import com.hms.modules.patientbilling.entity.PatientCharge;
import java.util.UUID;

@RestController
@RequestMapping({"/api/v1/laboratory/billing", "/api/v1/lab/billing"})
public class LabOrderBillingController {

    private final LabOrderBillingService service;

    public LabOrderBillingController(LabOrderBillingService service) {
        this.service = service;
    }

    @GetMapping("/order-items/{orderItemId}/charge-preview")
    public ResponseEntity<ApiResponse<LabOrderBillingService.ChargePreview>> previewCharge(
            @PathVariable UUID orderItemId) {
        return ResponseEntity.ok(ApiResponse.success(service.previewCharge(orderItemId), "Charge preview retrieved", null));
    }

    @PostMapping("/order-items/{orderItemId}/charge")
    public ResponseEntity<ApiResponse<PatientCharge>> createCharge(
            @PathVariable UUID orderItemId) {
        return ResponseEntity.ok(ApiResponse.success(service.createCharge(orderItemId), "Laboratory order item charged", null));
    }

    @GetMapping("/order-items/{orderItemId}/billable")
    public ResponseEntity<ApiResponse<Boolean>> isBillable(
            @PathVariable UUID orderItemId) {
        return ResponseEntity.ok(ApiResponse.success(service.isBillable(orderItemId), "Billable status retrieved", null));
    }
}
