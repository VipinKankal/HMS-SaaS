package com.hms.modules.pricing.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.pricing.dto.request.ServicePriceVersionCreateRequest;
import com.hms.modules.pricing.dto.request.BulkPriceVersionCreateRequest;
import com.hms.modules.pricing.dto.response.PricingCatalogResponse;
import com.hms.modules.pricing.dto.response.PricingImpactResponse;
import com.hms.modules.pricing.dto.response.ServicePriceVersionResponse;
import com.hms.modules.pricing.service.OwnerPricingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * FLOW-08 Service & Pricing Management for the Hospital Owner. All endpoints
 * require the HOSPITAL_OWNER role and are scoped to the caller's organization.
 * Fee changes are immutable versions - there is no in-place price update API.
 */
@io.swagger.v3.oas.annotations.tags.Tag(name = "pricing")
@RestController
@RequestMapping("/api/v1/owner/pricing")
public class OwnerPricingController {

    private final OwnerPricingService service;

    public OwnerPricingController(OwnerPricingService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "catalog Owner Pricing", description = "catalog Owner Pricing. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/catalog")
    public ResponseEntity<ApiResponse<PricingCatalogResponse>> catalog(
            @RequestParam String kind,
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) String search,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getCatalog(kind, branchId, search), "Pricing catalog loaded", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "versions Owner Pricing", description = "versions Owner Pricing. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/versions")
    public ResponseEntity<ApiResponse<List<ServicePriceVersionResponse>>> versions(
            @RequestParam String kind,
            @RequestParam UUID serviceId,
            @RequestParam(required = false) UUID branchId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listVersions(kind, serviceId, branchId), "Price versions loaded", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Owner Pricing", description = "create Owner Pricing. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/versions")
    public ResponseEntity<ApiResponse<ServicePriceVersionResponse>> create(
            @Valid @RequestBody ServicePriceVersionCreateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Price version created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Bulk Owner Pricing", description = "create Bulk Owner Pricing. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/versions/bulk")
    public ResponseEntity<ApiResponse<List<ServicePriceVersionResponse>>> createBulk(
            @Valid @RequestBody BulkPriceVersionCreateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.createBulk(request.updates()), "Bulk price versions created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "cancel Owner Pricing", description = "cancel Owner Pricing. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/versions/{versionId}/cancel")
    public ResponseEntity<ApiResponse<ServicePriceVersionResponse>> cancel(
            @PathVariable UUID versionId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.cancel(versionId), "Price version cancelled", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "impact Owner Pricing", description = "impact Owner Pricing. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/versions/{versionId}/impact")
    public ResponseEntity<ApiResponse<PricingImpactResponse>> impact(
            @PathVariable UUID versionId,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.impact(versionId, from, to), "Pricing impact loaded", requestId));
    }
}
