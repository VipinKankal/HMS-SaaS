package com.hms.modules.laboratory.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.hms.common.response.ApiResponse;
import com.hms.modules.laboratory.dto.request.LabPackagePriceRequest;
import com.hms.modules.laboratory.dto.response.LabPackagePriceResponse;
import com.hms.modules.laboratory.service.LabPackagePricingService;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/laboratory/package-pricing")
public class LabPackagePricingController {

    private final LabPackagePricingService service;

    public LabPackagePricingController(LabPackagePricingService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<LabPackagePriceResponse>>> catalog(
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(ApiResponse.success(service.catalog(branchId, search), "Laboratory package pricing retrieved", null));
    }

    @PostMapping("/preview")
    public ResponseEntity<ApiResponse<LabPackagePricingService.Preview>> preview(
            @Valid @RequestBody LabPackagePriceRequest request) {
        return ResponseEntity.ok(ApiResponse.success(service.preview(request), "Review package price preview before publication", null));
    }
    @PostMapping("/operations/{id}/publish")
    public Object publish(@PathVariable UUID id) { return ApiResponse.success(service.publishPreview(id),"Laboratory package price published",null); }
    @GetMapping("/catalog")
    public Object definitions(@RequestParam(required=false) UUID branchId,@RequestParam(required=false) String search) {
        return ApiResponse.success(service.definitions(branchId,search),"Laboratory packages and effective prices",null);
    }

    @GetMapping("/{priceId}")
    public ResponseEntity<ApiResponse<LabPackagePriceResponse>> getPrice(@PathVariable UUID priceId) {
        return ResponseEntity.ok(ApiResponse.success(service.getPrice(priceId), "Laboratory package price retrieved", null));
    }

    @GetMapping("/history/{packageId}")
    public ResponseEntity<ApiResponse<List<LabPackagePriceResponse>>> history(
            @PathVariable UUID packageId,
            @RequestParam(required = false) Integer compositionVersion,
            @RequestParam(required = false) UUID branchId) {
        return ResponseEntity.ok(ApiResponse.success(service.history(packageId, compositionVersion, branchId), "Package price history retrieved", null));
    }
}
