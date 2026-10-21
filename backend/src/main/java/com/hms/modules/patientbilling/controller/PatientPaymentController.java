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

import java.util.List;
import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.patientbilling.dto.request.PatientPaymentRequest;
import com.hms.modules.patientbilling.dto.request.PatientPaymentTransactionRequest;
import com.hms.modules.patientbilling.dto.response.PatientPaymentResponse;
import com.hms.modules.patientbilling.dto.response.PatientPaymentTransactionResponse;
import com.hms.modules.patientbilling.service.PatientPaymentService;
import com.hms.modules.patientbilling.service.PatientPaymentTransactionService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Patient Billing")
@RestController
@RequestMapping("/api/v1")
public class PatientPaymentController {

    private final PatientPaymentService service;
    private final PatientPaymentTransactionService transactionService;
    private final com.hms.common.idempotency.IdempotencyService idempotency;

    public PatientPaymentController(PatientPaymentService service,
                                    PatientPaymentTransactionService transactionService,
                                    com.hms.common.idempotency.IdempotencyService idempotency) {
        this.service = service;
        this.transactionService = transactionService;
        this.idempotency = idempotency;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Patient Payment", description = "list Patient Payment. Service authorization checks include PATIENT_PAYMENT_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/patient-payments")
    public ResponseEntity<ApiResponse<PageResponse<PatientPaymentResponse>>> list(
            @RequestParam(required = false) UUID patientId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(patientId, status, page, size), "Patient payments retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Patient Payment", description = "create Patient Payment. Service authorization checks include PATIENT_PAYMENT_CREATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/patient-bills/{billId}/payments")
    public ResponseEntity<ApiResponse<PatientPaymentResponse>> create(
            @PathVariable UUID billId,
            @Valid @RequestBody PatientPaymentRequest request,
            @org.springframework.web.bind.annotation.RequestHeader(name = "Idempotency-Key", required = false) String key,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        PatientPaymentResponse response = key == null ? service.create(billId, request)
                : idempotency.execute(key, "PAYMENT:" + billId, "PATIENT_PAYMENT_CREATE", request,
                    PatientPaymentResponse.class, () -> service.create(billId, request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                response, "Patient payment recorded", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Patient Payment", description = "get Patient Payment. Service authorization checks include PATIENT_PAYMENT_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/patient-payments/{paymentId}")
    public ResponseEntity<ApiResponse<PatientPaymentResponse>> get(
            @PathVariable UUID paymentId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(paymentId), "Patient payment retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Transaction Patient Payment", description = "create Transaction Patient Payment. Service authorization checks include PATIENT_PAYMENT_CREATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/patient-payments/{paymentId}/transactions")
    public ResponseEntity<ApiResponse<PatientPaymentTransactionResponse>> createTransaction(
            @PathVariable UUID paymentId,
            @Valid @RequestBody PatientPaymentTransactionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                transactionService.create(paymentId, request), "Payment transaction recorded", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Transactions Patient Payment", description = "list Transactions Patient Payment. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/patient-payments/{paymentId}/transactions")
    public ResponseEntity<ApiResponse<List<PatientPaymentTransactionResponse>>> listTransactions(
            @PathVariable UUID paymentId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                transactionService.listByPayment(paymentId), "Payment transactions retrieved", requestId));
    }
}
