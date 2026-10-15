package com.hms.saasbilling.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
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
import com.hms.saasbilling.dto.request.SaasCouponRequest;
import com.hms.saasbilling.dto.request.SaasCouponStatusUpdateRequest;
import com.hms.saasbilling.dto.response.SaasCouponResponse;
import com.hms.saasbilling.dto.response.SaasCouponUsageResponse;
import com.hms.saasbilling.service.SaasCouponService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "SaaS Billing")
@RestController
@RequestMapping({"/api/v1/saas-coupons", "/api/v1/saas/coupons"})
public class SaasCouponController {

    private final SaasCouponService service;

    public SaasCouponController(SaasCouponService service) {
        this.service = service;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "list Saas Coupon", description = "list Saas Coupon. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<SaasCouponResponse>>> list(
            @RequestParam(required = false) UUID companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(companyId, page, size), "SaaS coupons retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "get Saas Coupon", description = "get Saas Coupon. Service authorization checks include COMPANY_ADMIN, SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SaasCouponResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "SaaS coupon retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "create Saas Coupon", description = "create Saas Coupon. Service authorization checks include COMPANY_ADMIN, SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<SaasCouponResponse>> create(
            @Valid @RequestBody SaasCouponRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "SaaS coupon created", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "update Saas Coupon", description = "update Saas Coupon. Service authorization checks include COMPANY_ADMIN, SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<SaasCouponResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody SaasCouponRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "SaaS coupon updated", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "update Status Saas Coupon", description = "update Status Saas Coupon. Service authorization checks include COMPANY_ADMIN, SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<SaasCouponResponse>> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody SaasCouponStatusUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.setStatus(id, request.status()), "SaaS coupon status updated", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "list Usages Saas Coupon", description = "list Usages Saas Coupon. Service authorization checks include COMPANY_ADMIN, SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}/usages")
    public ResponseEntity<ApiResponse<List<SaasCouponUsageResponse>>> listUsages(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listUsages(id), "SaaS coupon usages retrieved", requestId));
    }
}
