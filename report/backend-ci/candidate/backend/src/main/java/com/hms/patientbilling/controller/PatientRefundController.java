package com.hms.modules.patientbilling.controller;


import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.patientbilling.dto.request.PatientRefundRequest;
import com.hms.modules.patientbilling.dto.response.PatientRefundResponse;
import com.hms.modules.patientbilling.service.PatientRefundService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Patient Billing")
@RestController
@RequestMapping("/api/v1/patient-refunds")
public class PatientRefundController {

    private final PatientRefundService service;
    private final com.hms.common.idempotency.IdempotencyService idempotency;

    public PatientRefundController(PatientRefundService service, com.hms.common.idempotency.IdempotencyService idempotency) {
        this.service = service;
        this.idempotency = idempotency;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Patient Refund", description = "list Patient Refund. Service authorization checks include PATIENT_REFUND_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<PatientRefundResponse>>> list(
            @RequestParam(required = false) UUID patientId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(patientId, status, page, size), "Patient refunds retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Patient Refund", description = "get Patient Refund. Service authorization checks include PATIENT_REFUND_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{refundId}")
    public ResponseEntity<ApiResponse<PatientRefundResponse>> get(
            @PathVariable UUID refundId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(refundId), "Patient refund retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "request Patient Refund", description = "request Patient Refund. Service authorization checks include PATIENT_REFUND_REQUEST. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<PatientRefundResponse>> request(
            @Valid @RequestBody PatientRefundRequest request,
            @org.springframework.web.bind.annotation.RequestHeader(name = "Idempotency-Key", required = false) String key,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        PatientRefundResponse response = key == null ? service.request(request)
                : idempotency.execute(key, "REFUND", "PATIENT_REFUND_REQUEST", request,
                    PatientRefundResponse.class, () -> service.request(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                response, "Patient refund requested", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "approve Patient Refund", description = "approve Patient Refund. Service authorization checks include PATIENT_REFUND_APPROVE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{refundId}/approve")
    public ResponseEntity<ApiResponse<PatientRefundResponse>> approve(
            @PathVariable UUID refundId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.approve(refundId), "Patient refund approved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "process Patient Refund", description = "process Patient Refund. Service authorization checks include PATIENT_REFUND_PROCESS. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{refundId}/process")
    public ResponseEntity<ApiResponse<PatientRefundResponse>> process(
            @PathVariable UUID refundId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.process(refundId), "Patient refund processed", requestId));
    }
}
