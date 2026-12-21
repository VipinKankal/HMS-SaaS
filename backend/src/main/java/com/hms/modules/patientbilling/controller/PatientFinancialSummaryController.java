package com.hms.modules.patientbilling.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.ipd.service.IpdBillingService;
import com.hms.modules.patientbilling.dto.response.PatientFinancialSummaryResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/patients")
public class PatientFinancialSummaryController {
    private final IpdBillingService billingService;

    public PatientFinancialSummaryController(IpdBillingService billingService) {
        this.billingService = billingService;
    }

    @GetMapping("/{patientId}/financial-summary")
    public ResponseEntity<ApiResponse<PatientFinancialSummaryResponse>> get(
            @PathVariable UUID patientId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                billingService.patientFinancialSummary(patientId),
                "Patient financial summary retrieved",
                requestId));
    }
}
