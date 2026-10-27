package com.hms.modules.radiology.controller;

import com.hms.common.response.ApiResponse;
import com.hms.modules.pricing.service.RadiologyPricing;
import com.hms.modules.radiology.service.RadiologyBillingService;
import com.hms.security.AuthorizationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/radiology/billing")
@Tag(name="Radiology")
public class RadiologyBillingController {
    private final RadiologyBillingService billing;
    private final RadiologyPricing prices;
    private final AuthorizationService auth;
    public RadiologyBillingController(RadiologyBillingService billing,RadiologyPricing prices,AuthorizationService auth) {
        this.billing=billing;this.prices=prices;this.auth=auth;
    }
    @Operation(summary="Preview an imaging charge", description="Returns the billing preview for an imaging order.")
    @GetMapping("/orders/{id}/preview") public Object preview(@PathVariable UUID id) {
        return ApiResponse.success(billing.preview(id),"Imaging charge preview",null);
    }
    @Operation(summary="Create an immutable imaging charge snapshot", description="Creates or returns the idempotent billing snapshot for an imaging order.")
    @PostMapping("/orders/{id}/charge") public Object charge(@PathVariable UUID id) {
        return ApiResponse.success(billing.charge(id),"Imaging charge snapshot",null);
    }
    @Operation(summary="Resolve the applicable imaging price", description="Returns the active branch-aware price for an imaging procedure.")
    @GetMapping("/effective/{id}") public Object effective(@PathVariable UUID id) {
        auth.requireAnyRole("RECEPTIONIST","HOSPITAL_ADMIN","HOSPITAL_OWNER","DOCTOR","RADIOLOGIST");
        return ApiResponse.success(prices.resolve(auth.requireOrganizationId(),id,auth.requireBranchId(),Instant.now()),"Applicable imaging price",null);
    }
}
