package com.hms.modules.pricing.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.exception.BusinessValidationException;
import com.hms.modules.pricing.service.RadiologyPricing;
import com.hms.modules.radiology.service.RadiologyBillingService;
import com.hms.security.AuthorizationService;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/v1/owner/radiology-pricing")
public class RadiologyPricingController {
    private final RadiologyPricing service;
    private final com.hms.modules.pricing.service.RadiologyPricingImport imports;
    private final com.hms.modules.pricing.service.RadiologyPricingAnalytics analytics;
    public RadiologyPricingController(RadiologyPricing service,com.hms.modules.pricing.service.RadiologyPricingImport imports,com.hms.modules.pricing.service.RadiologyPricingAnalytics analytics) {this.service=service;this.imports=imports;this.analytics=analytics;}
    @GetMapping("/services") public Object catalog(@RequestParam(required=false) UUID branchId,@RequestParam(required=false) String search) {
        return ApiResponse.success(service.catalog(branchId,search),"Imaging prices",null);
    }
    @PostMapping("/preview") public Object preview(@RequestBody RadiologyPricing.Batch batch) {
        return ApiResponse.success(service.preview(batch),"Persisted pricing preview",null);
    }
    @PostMapping("/operations/{id}/publish") public Object publish(@PathVariable UUID id) {
        return ApiResponse.success(service.publish(id),"Imaging prices published",null);
    }
    @GetMapping("/history") public Object history(@RequestParam(required=false) UUID procedureId,@RequestParam(required=false) UUID branchId) {
        return ApiResponse.success(service.history(procedureId,branchId),"Immutable imaging history",null);
    }
    @GetMapping(value="/import-template",produces="text/csv") public String template() {return imports.template();}
    @PostMapping("/import/validate") public Object validate(@RequestParam org.springframework.web.multipart.MultipartFile file,@RequestParam String mode) throws java.io.IOException {
        return ApiResponse.success(imports.validate(file,mode),"Upload validation; confirmation required",null);
    }
    @GetMapping(value="/export",produces="text/csv") public String export(@RequestParam(required=false) UUID branchId,@RequestParam String view) {return imports.export(branchId,view);}
    @GetMapping("/analytics") public Object analytics(@RequestParam(required=false) UUID branchId,@RequestParam(required=false) UUID procedureId,
            @RequestParam(required=false) Instant from,@RequestParam(required=false) Instant to) {
        return ApiResponse.success(analytics.read(branchId,procedureId,from,to),"Imaging pricing analytics",null);
    }
}
