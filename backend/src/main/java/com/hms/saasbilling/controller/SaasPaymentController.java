package com.hms.saasbilling.controller;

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
import com.hms.saasbilling.dto.request.SaasPaymentRequest;
import com.hms.saasbilling.dto.response.SaasPaymentResponse;
import com.hms.saasbilling.service.SaasPaymentService;
@RestController
@RequestMapping("/api/v1")
public class SaasPaymentController {

    private final SaasPaymentService service;
    private final com.hms.common.idempotency.IdempotencyService idempotency;

    public SaasPaymentController(SaasPaymentService service,
                                 com.hms.common.idempotency.IdempotencyService idempotency) {
        this.service = service;
        this.idempotency = idempotency;
    }

    @GetMapping({"/saas-payments", "/saas/payments"})
    public ResponseEntity<ApiResponse<PageResponse<SaasPaymentResponse>>> list(
            @RequestParam(required = false) UUID companyId,
            @RequestParam(required = false) UUID organizationId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(companyId, organizationId, status, page, size),
                "SaaS payments retrieved", requestId));
    }

    @GetMapping({"/saas-payments/{paymentId}", "/saas/payments/{paymentId}"})
    public ResponseEntity<ApiResponse<SaasPaymentResponse>> get(
            @PathVariable UUID paymentId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(paymentId), "SaaS payment retrieved", requestId));
    }

    @GetMapping({"/saas-invoices/{invoiceId}/payments", "/saas/invoices/{invoiceId}/payments"})
    public ResponseEntity<ApiResponse<List<SaasPaymentResponse>>> listByInvoice(
            @PathVariable UUID invoiceId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByInvoice(invoiceId), "SaaS invoice payments retrieved", requestId));
    }

    @PostMapping({"/saas-invoices/{invoiceId}/payments", "/saas/invoices/{invoiceId}/payments"})
    public ResponseEntity<ApiResponse<SaasPaymentResponse>> create(
            @PathVariable UUID invoiceId,
            @Valid @RequestBody SaasPaymentRequest request,
            @org.springframework.web.bind.annotation.RequestHeader(name = "Idempotency-Key", required = false) String key,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        SaasPaymentResponse response = key == null ? service.create(invoiceId, request)
                : idempotency.execute(key, "SAAS_PAYMENT:" + invoiceId, "SAAS_PAYMENT_CREATE", request,
                    SaasPaymentResponse.class, () -> service.create(invoiceId, request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                response, "SaaS payment recorded", requestId));
    }
}
