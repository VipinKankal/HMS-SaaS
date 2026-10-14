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
import com.hms.saasbilling.dto.request.SaasRefundRequest;
import com.hms.saasbilling.dto.response.SaasRefundResponse;
import com.hms.saasbilling.service.SaasRefundService;
@RestController
@RequestMapping("/api/v1/saas/refunds")
public class SaasRefundController {

    private final SaasRefundService service;

    public SaasRefundController(SaasRefundService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<SaasRefundResponse>>> list(
            @RequestParam(required = false) UUID companyId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(companyId, status, page, size), "SaaS refunds retrieved", requestId));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SaasRefundResponse>> create(
            @Valid @RequestBody SaasRefundRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "SaaS refund requested", requestId));
    }

    @PostMapping("/{refundId}/approve")
    public ResponseEntity<ApiResponse<SaasRefundResponse>> approve(
            @PathVariable UUID refundId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.approve(refundId), "SaaS refund approved", requestId));
    }

    @PostMapping("/{refundId}/process")
    public ResponseEntity<ApiResponse<SaasRefundResponse>> process(
            @PathVariable UUID refundId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.process(refundId), "SaaS refund processed", requestId));
    }
}
