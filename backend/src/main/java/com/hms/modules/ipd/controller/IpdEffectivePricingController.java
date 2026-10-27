package com.hms.modules.ipd.controller;

import com.hms.common.response.ApiResponse;
import com.hms.modules.pricing.service.IpdPricingService;
import com.hms.security.AuthorizationService;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/ipd-pricing")
@io.swagger.v3.oas.annotations.tags.Tag(name="Inpatient Care")
public class IpdEffectivePricingController {
    private final IpdPricingService pricing;private final AuthorizationService auth;
    public IpdEffectivePricingController(IpdPricingService pricing,AuthorizationService auth) {this.pricing=pricing;this.auth=auth;}
    public record Availability(String status,IpdPricingService.Effective price) {}
    private void authorize() {
        if(!auth.hasRole("HOSPITAL_OWNER")) auth.requireAnyPermission("RECEP_ADMISSION_VIEW","RECEP_BED_VIEW","IPD_VIEW");
    }
    @GetMapping("/admission")
    @io.swagger.v3.oas.annotations.Operation(summary="Read the current branch admission fee",description="Requires existing IPD admission or bed-view authorization. Hospital and branch are derived from the authenticated identity.")
    public Object admission() {
        authorize();var org=auth.requireOrganizationId();var price=pricing.resolve(org,"IPD_ADMISSION",org,auth.requireBranchId(),Instant.now());
        return ApiResponse.success(new Availability(price==null?"PRICING_REQUIRED":"CONFIGURED",price),"Effective admission pricing",null);
    }
    @GetMapping("/beds/{bedId}")
    @io.swagger.v3.oas.annotations.Operation(summary="Read an applicable bed, room or ward tariff",description="Requires existing IPD admission or bed-view authorization and enforces the authenticated hospital and branch. This route cannot publish prices.")
    public Object bed(@PathVariable UUID bedId) {
        authorize();var price=pricing.accommodation(auth.requireOrganizationId(),auth.requireBranchId(),bedId,Instant.now());
        return ApiResponse.success(new Availability(price==null?"PRICING_REQUIRED":"CONFIGURED",price),"Effective accommodation pricing",null);
    }
}
