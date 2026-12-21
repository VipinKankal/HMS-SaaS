package com.hms.modules.pricing.controller;

import com.hms.common.response.ApiResponse;
import com.hms.modules.pricing.service.IpdPricingService;
import com.hms.modules.pricing.service.IpdPricingAnalytics;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/v1/owner/ipd-pricing")
public class IpdPricingController {
    private final IpdPricingService pricing;
    private final IpdPricingAnalytics analytics;
    private final com.hms.modules.ipd.service.IpdFinancialService finance;

    public IpdPricingController(IpdPricingService pricing, IpdPricingAnalytics analytics,
            com.hms.modules.ipd.service.IpdFinancialService finance) {
        this.pricing = pricing;
        this.analytics = analytics;
        this.finance = finance;
    }

    @GetMapping("/taxes")
    public Object taxes(@RequestParam(required = false) UUID branchId) {
        return ApiResponse.success(finance.taxes(branchId), "IPD tax history", null);
    }

    @PostMapping("/taxes")
    public Object tax(@RequestBody com.hms.modules.ipd.service.IpdFinancialService.Tax request) {
        return ApiResponse.success(finance.tax(request), "IPD tax published", null);
    }

    @GetMapping("/branches")
    public Object branches() {
        return ApiResponse.success(pricing.branches(), "Branches", null);
    }

    @GetMapping("/billing-services")
    public Object billingServices(@RequestParam(required = false) UUID branchId) {
        return ApiResponse.success(pricing.billingServices(branchId), "IPD billing services", null);
    }

    @GetMapping("/payment-methods")
    public Object paymentMethods() {
        return ApiResponse.success(pricing.paymentMethods(), "Hospital payment methods", null);
    }

    @GetMapping("/catalog")
    public Object catalog(@RequestParam(defaultValue = "IPD_BED") String kind,
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) String search, @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return ApiResponse.success(pricing.catalog(kind, branchId, search, status, page, size), "IPD pricing catalog",
                null);
    }

    @PostMapping({ "/initial/preview", "/bulk-initial/preview", "/revisions/preview", "/bulk-revision/preview" })
    public Object preview(@RequestBody IpdPricingService.Batch batch) {
        return ApiResponse.success(pricing.preview(batch), "IPD preview", null);
    }

    @PostMapping("/adjustments/preview")
    public Object adjustments(@RequestBody List<IpdPricingService.Adjustment> rows) {
        return ApiResponse.success(pricing.adjustments(rows), "Revision preview", null);
    }

    public record Publish(UUID operationId) {
    }

    @PostMapping("/publish")
    public Object publish(@RequestBody Publish request) {
        return ApiResponse.success(pricing.publish(request.operationId()), "Prices published", null);
    }

    @GetMapping("/history")
    public Object history(@RequestParam(required = false) String kind, @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) UUID branchId, @RequestParam(defaultValue = "false") boolean upcoming,
            @RequestParam(defaultValue = "false") boolean categoryPricing,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return ApiResponse.success(pricing.history(kind, serviceId, branchId, upcoming, categoryPricing, page, size),
                "Price history", null);
    }

    @GetMapping("/packages")
    public Object packages(@RequestParam(required = false) UUID branchId, @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return ApiResponse.success(pricing.packagesForRead(branchId, search, page, size), "IPD package pricing", null);
    }

    @GetMapping("/pending")
    public Object pending(@RequestParam(defaultValue = "IPD_BED") String kind,
            @RequestParam(required = false) UUID branchId, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return catalog(kind, branchId, null, "PRICING_REQUIRED", page, size);
    }

    @GetMapping("/upcoming")
    public Object upcoming(@RequestParam(required = false) UUID branchId, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return history(null, null, branchId, true, false, page, size);
    }

    @GetMapping({ "/overview", "/analytics" })
    public Object analytics(@RequestParam(required = false) UUID branchId, @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to) {
        return ApiResponse.success(analytics.overview(branchId, from, to), "IPD analytics", null);
    }

    @GetMapping("/reconciliation")
    public Object reconciliation(@RequestParam(required = false) UUID branchId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return ApiResponse.success(analytics.reconciliation(branchId, page, size), "IPD reconciliation", null);
    }
}
