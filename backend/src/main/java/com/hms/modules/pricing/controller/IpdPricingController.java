package com.hms.modules.pricing.controller;

import com.hms.common.response.ApiResponse;
import com.hms.modules.pricing.service.IpdPricingService;
import com.hms.modules.pricing.service.IpdPricingAnalytics;
import com.hms.security.AuthorizationService;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/v1/owner/ipd-pricing")
@io.swagger.v3.oas.annotations.tags.Tag(name="Owner IPD Pricing")
public class IpdPricingController {
    private final IpdPricingService pricing;
    private final IpdPricingAnalytics analytics;
    private final com.hms.modules.ipd.service.IpdFinancialService finance;
    public IpdPricingController(IpdPricingService pricing,IpdPricingAnalytics analytics,com.hms.modules.ipd.service.IpdFinancialService finance) { this.pricing=pricing;this.analytics=analytics;this.finance=finance; }
    @GetMapping("/taxes")
    @io.swagger.v3.oas.annotations.Operation(summary="Read verified service-wise IPD tax configuration")
    public Object taxes(@RequestParam(required=false) UUID branchId) {return ApiResponse.success(finance.taxes(branchId),"IPD tax history",null);}
    @PostMapping("/taxes")
    @io.swagger.v3.oas.annotations.Operation(summary="Publish verified effective-dated IPD tax configuration")
    public Object tax(@RequestBody com.hms.modules.ipd.service.IpdFinancialService.Tax request) {return ApiResponse.success(finance.tax(request),"IPD tax published",null);}
    @GetMapping("/branches")
    @io.swagger.v3.oas.annotations.Operation(summary="List hospital branches for IPD pricing")
    public Object branches() { return ApiResponse.success(pricing.branches(),"Branches",null); }
    @GetMapping("/billing-services")
    @io.swagger.v3.oas.annotations.Operation(summary="Read IPD billing service identities for verified tax setup")
    public Object billingServices(@RequestParam(required=false) UUID branchId) {return ApiResponse.success(pricing.billingServices(branchId),"IPD billing services",null);}
    @GetMapping("/catalog")
    @io.swagger.v3.oas.annotations.Operation(summary="Search paginated IPD pricing inventory")
    public Object catalog(@RequestParam(defaultValue="IPD_BED") String kind,@RequestParam(required=false) UUID branchId,
                          @RequestParam(required=false) String search,@RequestParam(required=false) String status,
                          @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="25") int size) {
        return ApiResponse.success(pricing.catalog(kind,branchId,search,status,page,size),"IPD pricing catalog",null);
    }
    @PostMapping({"/initial/preview","/bulk-initial/preview","/revisions/preview","/bulk-revision/preview"})
    @io.swagger.v3.oas.annotations.Operation(summary="Validate and persist IPD publication preview")
    public Object preview(@RequestBody IpdPricingService.Batch batch) { return ApiResponse.success(pricing.preview(batch),"IPD preview",null); }
    @PostMapping("/adjustments/preview")
    @io.swagger.v3.oas.annotations.Operation(summary="Preview server-calculated IPD fixed or percentage revisions")
    public Object adjustments(@RequestBody List<IpdPricingService.Adjustment> rows) { return ApiResponse.success(pricing.adjustments(rows),"Revision preview",null); }
    public record Publish(UUID operationId) {}
    @PostMapping("/publish")
    @io.swagger.v3.oas.annotations.Operation(summary="Atomically publish IPD preview with stale and retry protection")
    public Object publish(@RequestBody Publish request) { return ApiResponse.success(pricing.publish(request.operationId()),"Prices published",null); }
    @GetMapping("/history")
    @io.swagger.v3.oas.annotations.Operation(summary="Read immutable IPD price history and scheduled versions")
    public Object history(@RequestParam(required=false) String kind,@RequestParam(required=false) UUID serviceId,
                          @RequestParam(required=false) UUID branchId,@RequestParam(defaultValue="false") boolean upcoming,
                          @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="25") int size) {
        return ApiResponse.success(pricing.history(kind,serviceId,branchId,upcoming,page,size),"Price history",null);
    }
    @GetMapping("/packages")
    @io.swagger.v3.oas.annotations.Operation(summary="Read paginated IPD package pricing catalog")
    public Object packages(@RequestParam(required=false) UUID branchId,@RequestParam(required=false) String search,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="25") int size) {
        return catalog("IPD_PACKAGE",branchId,search,null,page,size);
    }
    @GetMapping("/pending")
    @io.swagger.v3.oas.annotations.Operation(summary="Read inventory pending initial IPD pricing")
    public Object pending(@RequestParam(defaultValue="IPD_BED") String kind,@RequestParam(required=false) UUID branchId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="25") int size) {
        return catalog(kind,branchId,null,"PRICING_REQUIRED",page,size);
    }
    @GetMapping("/upcoming")
    @io.swagger.v3.oas.annotations.Operation(summary="Read future effective IPD pricing revisions")
    public Object upcoming(@RequestParam(required=false) UUID branchId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="25") int size) {
        return history(null,null,branchId,true,page,size);
    }
    @GetMapping({"/overview","/analytics"})
    @io.swagger.v3.oas.annotations.Operation(summary="Read observed IPD activity and charge totals")
    public Object analytics(@RequestParam(required=false) UUID branchId,@RequestParam(required=false) Instant from,@RequestParam(required=false) Instant to) {
        return ApiResponse.success(analytics.overview(branchId,from,to),"IPD analytics",null);
    }
    @GetMapping("/reconciliation")
    @io.swagger.v3.oas.annotations.Operation(summary="List IPD reconciliation candidates")
    public Object reconciliation(@RequestParam(required=false) UUID branchId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="25") int size) {
        return ApiResponse.success(analytics.reconciliation(branchId,page,size),"IPD reconciliation",null);
    }
}
