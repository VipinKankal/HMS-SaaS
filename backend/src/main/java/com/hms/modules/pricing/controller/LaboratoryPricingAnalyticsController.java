package com.hms.modules.pricing.controller;
import com.hms.modules.pricing.service.LaboratoryPricingAnalytics;
import com.hms.common.response.ApiResponse;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.UUID;
@RestController
@RequestMapping("/api/v1/laboratory/pricing/analytics")
@io.swagger.v3.oas.annotations.tags.Tag(name="pricing")
public class LaboratoryPricingAnalyticsController {
    private final LaboratoryPricingAnalytics service;
    public LaboratoryPricingAnalyticsController(LaboratoryPricingAnalytics service){this.service=service;}
    @GetMapping public Object read(@RequestParam(required=false) UUID branchId,@RequestParam(required=false) Instant from,@RequestParam(required=false) Instant to){return ApiResponse.success(service.read(branchId,from,to),"Laboratory pricing analytics",null);}
}
