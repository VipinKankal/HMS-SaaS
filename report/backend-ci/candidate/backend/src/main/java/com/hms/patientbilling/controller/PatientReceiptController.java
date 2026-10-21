package com.hms.modules.patientbilling.controller;


import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.patientbilling.dto.response.PatientReceiptResponse;
import com.hms.modules.patientbilling.service.PatientReceiptService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Patient Billing")
@RestController
@RequestMapping("/api/v1/patient-receipts")
public class PatientReceiptController {

    private final PatientReceiptService service;

    public PatientReceiptController(PatientReceiptService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Patient Receipt", description = "list Patient Receipt. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<PatientReceiptResponse>>> list(
            @RequestParam(required = false) UUID patientId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(patientId, page, size), "Patient receipts retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Patient Receipt", description = "get Patient Receipt. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{receiptId}")
    public ResponseEntity<ApiResponse<PatientReceiptResponse>> get(
            @PathVariable UUID receiptId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(receiptId), "Patient receipt retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "pdf Patient Receipt", description = "pdf Patient Receipt. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{receiptId}/pdf")
    public ResponseEntity<ApiResponse<Void>> pdf(
            @PathVariable UUID receiptId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        service.get(receiptId);
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).body(ApiResponse.success(
                null, "Receipt PDF generation is not yet supported", requestId));
    }
}