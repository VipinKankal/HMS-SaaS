package com.hms.modules.laboratory.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.hms.common.response.ApiResponse;
import com.hms.modules.laboratory.dto.request.LabPackagePriceRequest;
import com.hms.modules.laboratory.dto.response.LabPackagePriceResponse;
import com.hms.modules.laboratory.service.LabPackagePricingService;
import java.util.List;
import java.util.UUID;

@io.swagger.v3.oas.annotations.tags.Tag(name = "pricing")
@RestController
@RequestMapping("/api/v1/laboratory/package-pricing")
public class LabPackagePricingController {

    private final LabPackagePricingService service;

    public LabPackagePricingController(LabPackagePricingService service) {
        this.service = service;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "catalog Lab Package Pricing", description = "catalog Lab Package Pricing. Requires HOSPITAL_OWNER.")
    @GetMapping
    public ResponseEntity<ApiResponse<List<LabPackagePriceResponse>>> catalog(
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(ApiResponse.success(service.catalog(branchId, search), "Laboratory package pricing retrieved", null));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "publish Lab Package Price", description = "publish a package price version. Requires HOSPITAL_OWNER.")
    @PostMapping
    public ResponseEntity<ApiResponse<LabPackagePriceResponse>> publish(
            @Valid @RequestBody LabPackagePriceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.publishPrice(request), "Laboratory package price published", null));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "get Lab Package Price", description = "get a package price. Requires HOSPITAL_OWNER.")
    @GetMapping("/{priceId}")
    public ResponseEntity<ApiResponse<LabPackagePriceResponse>> getPrice(@PathVariable UUID priceId) {
        return ResponseEntity.ok(ApiResponse.success(service.getPrice(priceId), "Laboratory package price retrieved", null));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "package price history", description = "immutable package price history. Requires HOSPITAL_OWNER.")
    @GetMapping("/history/{packageId}")
    public ResponseEntity<ApiResponse<List<LabPackagePriceResponse>>> history(
            @PathVariable UUID packageId,
            @RequestParam(required = false) Integer compositionVersion,
            @RequestParam(required = false) UUID branchId) {
        return ResponseEntity.ok(ApiResponse.success(service.history(packageId, compositionVersion, branchId), "Package price history retrieved", null));
    }
}
