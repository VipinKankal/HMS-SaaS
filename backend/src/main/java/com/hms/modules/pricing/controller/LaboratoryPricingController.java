package com.hms.modules.pricing.controller;

import com.hms.modules.pricing.service.LaboratoryPricing;
import com.hms.security.AuthorizationService;
import com.hms.common.response.ApiResponse;
import com.hms.common.exception.BusinessValidationException;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.*;
@RestController
@RequestMapping("/api/v1/laboratory/pricing")
public class LaboratoryPricingController {
    private final LaboratoryPricing service;
    private final AuthorizationService auth;
    public LaboratoryPricingController(LaboratoryPricing service, AuthorizationService auth) {
        this.service=service; this.auth=auth;
    }
    @GetMapping
    public Object catalog(@RequestParam(required=false) UUID branchId,@RequestParam(required=false) String search) {
        return ApiResponse.success(service.catalog(branchId,search),"Laboratory pricing",null);
    }
    @PostMapping("/preview")
    public Object preview(@RequestBody List<LaboratoryPricing.Row> rows) {
        return ApiResponse.success(service.preview(rows),"Validated preview",null);
    }
    @PostMapping("/adjustments/preview")
    public Object adjustments(@RequestBody List<LaboratoryPricing.Adjustment> rows) {
        return ApiResponse.success(service.previewAdjustments(rows),"Validated adjustment preview",null);
    }
    @PostMapping("/operations/{id}/publish")
    public Object publish(@PathVariable UUID id) {
        return ApiResponse.success(service.publish(id),"Pricing published",null);
    }
    @GetMapping("/history/{testId}")
    public Object history(@PathVariable UUID testId,@RequestParam(required=false) UUID branchId) {
        return ApiResponse.success(service.history(testId,branchId),"Immutable history",null);
    }
    @GetMapping("/effective/{testId}")
    public Object effective(@PathVariable UUID testId,@RequestParam(required=false) UUID branchId) {
        auth.requireAnyRole("HOSPITAL_OWNER","HOSPITAL_ADMIN","RECEPTIONIST","DOCTOR","LAB_STAFF","LAB_TECHNICIAN");
        UUID branch=auth.hasRole("HOSPITAL_OWNER")?branchId:auth.requireBranchId();
        var price=service.resolve(auth.requireOrganizationId(),testId,branch,Instant.now());
        if(price==null) throw new BusinessValidationException("PRICING_NOT_CONFIGURED","No effective laboratory price is configured");
        return ApiResponse.success(price,"Effective laboratory price",null);
    }
}
