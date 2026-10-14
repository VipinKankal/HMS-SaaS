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

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.saasbilling.dto.request.SaasInvoiceCreateRequest;
import com.hms.saasbilling.dto.response.SaasInvoiceResponse;
import com.hms.saasbilling.service.SaasInvoiceService;
@RestController
@RequestMapping({"/api/v1/saas-invoices", "/api/v1/saas/invoices"})
public class SaasInvoiceController {

    private final SaasInvoiceService service;
    private final com.hms.common.idempotency.IdempotencyService idempotency;

    public SaasInvoiceController(SaasInvoiceService service,
                                 com.hms.common.idempotency.IdempotencyService idempotency) {
        this.service = service;
        this.idempotency = idempotency;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<SaasInvoiceResponse>>> list(
            @RequestParam(required = false) UUID companyId,
            @RequestParam(required = false) UUID organizationId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(companyId, organizationId, status, page, size),
                "SaaS invoices retrieved", requestId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SaasInvoiceResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "SaaS invoice retrieved", requestId));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SaasInvoiceResponse>> create(
            @Valid @RequestBody SaasInvoiceCreateRequest request,
            @org.springframework.web.bind.annotation.RequestHeader(name = "Idempotency-Key", required = false) String key,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        SaasInvoiceResponse response = key == null ? service.create(request)
                : idempotency.execute(key, "SAAS_INVOICE", "SAAS_INVOICE_CREATE", request,
                    SaasInvoiceResponse.class, () -> service.create(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                response, "SaaS invoice created", requestId));
    }

    @PostMapping("/{id}/issue")
    public ResponseEntity<ApiResponse<SaasInvoiceResponse>> issue(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.issue(id), "SaaS invoice issued", requestId));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<SaasInvoiceResponse>> cancel(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.cancel(id), "SaaS invoice cancelled", requestId));
    }
}
