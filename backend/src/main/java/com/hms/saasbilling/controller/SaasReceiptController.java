package com.hms.saasbilling.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.saasbilling.dto.response.SaasReceiptResponse;
import com.hms.saasbilling.service.SaasReceiptService;
@RestController
@RequestMapping("/api/v1")
public class SaasReceiptController {

    private final SaasReceiptService service;

    public SaasReceiptController(SaasReceiptService service) {
        this.service = service;
    }

    @GetMapping("/saas-receipts")
    public ResponseEntity<ApiResponse<PageResponse<SaasReceiptResponse>>> list(
            @RequestParam(required = false) UUID companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(companyId, page, size), "SaaS receipts retrieved", requestId));
    }

    @GetMapping("/saas-receipts/{id}")
    public ResponseEntity<ApiResponse<SaasReceiptResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "SaaS receipt retrieved", requestId));
    }

    @GetMapping("/saas-invoices/{invoiceId}/receipts")
    public ResponseEntity<ApiResponse<List<SaasReceiptResponse>>> listByInvoice(
            @PathVariable UUID invoiceId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByInvoice(invoiceId), "SaaS invoice receipts retrieved", requestId));
    }
}
