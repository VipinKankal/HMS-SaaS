package com.hms.modules.ipd.controller;

import com.hms.common.response.ApiResponse;
import com.hms.modules.pricing.service.IpdPricingService;
import com.hms.security.AuthorizationService;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/ipd-pricing")
public class IpdEffectivePricingController {
    private final IpdPricingService pricing;private final AuthorizationService auth;
    public IpdEffectivePricingController(IpdPricingService pricing,AuthorizationService auth) {this.pricing=pricing;this.auth=auth;}
    public record Availability(String status,IpdPricingService.Effective price) {}
    private void authorize(boolean bedTransfer) {
        if (auth.hasRole("HOSPITAL_OWNER")) return;
        if (bedTransfer) {
            auth.requireAnyPermission("RECEP_ADMISSION_VIEW", "RECEP_BED_VIEW", "IPD_VIEW", "IPD_BED_TRANSFER");
        } else {
            auth.requireAnyPermission("RECEP_ADMISSION_VIEW", "RECEP_BED_VIEW", "IPD_VIEW");
        }
    }
    @GetMapping("/admission")
    public Object admission() {
        authorize(false);var org=auth.requireOrganizationId();var price=pricing.resolve(org,"IPD_ADMISSION",org,auth.requireBranchId(),Instant.now());
        return ApiResponse.success(new Availability(price==null?"PRICING_REQUIRED":"CONFIGURED",price),"Effective admission pricing",null);
    }
    @GetMapping("/beds/{bedId}")
    public Object bed(@PathVariable UUID bedId) {
        authorize(true);var price=pricing.accommodation(auth.requireOrganizationId(),auth.requireBranchId(),bedId,Instant.now());
        return ApiResponse.success(new Availability(price==null?"PRICE_PENDING":"PRICE_READY",price),"Effective accommodation pricing",null);
    }
}
