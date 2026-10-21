package com.hms.modules.saasbilling.controller;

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
import com.hms.modules.saasbilling.dto.request.SaasInvoiceCreateRequest;
import com.hms.modules.saasbilling.dto.response.SaasInvoiceResponse;
import com.hms.modules.saasbilling.service.SaasInvoiceService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "SaaS Billing")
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
    @io.swagger.v3.oas.annotations.Operation(summary = "list Saas Invoice", description = "list Saas Invoice. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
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
    @io.swagger.v3.oas.annotations.Operation(summary = "get Saas Invoice", description = "get Saas Invoice. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SaasInvoiceResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "SaaS invoice retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Saas Invoice", description = "create Saas Invoice. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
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
    @io.swagger.v3.oas.annotations.Operation(summary = "issue Saas Invoice", description = "issue Saas Invoice. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/issue")
    public ResponseEntity<ApiResponse<SaasInvoiceResponse>> issue(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.issue(id), "SaaS invoice issued", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "cancel Saas Invoice", description = "cancel Saas Invoice. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<SaasInvoiceResponse>> cancel(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.cancel(id), "SaaS invoice cancelled", requestId));
    }
}
