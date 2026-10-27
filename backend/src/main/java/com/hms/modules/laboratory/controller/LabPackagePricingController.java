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

    @io.swagger.v3.oas.annotations.Operation(summary = "Preview laboratory package price", description = "Persists a short-lived price preview bound to the current package composition. Requires HOSPITAL_OWNER.")
    @PostMapping("/preview")
    public ResponseEntity<ApiResponse<LabPackagePricingService.Preview>> preview(
            @Valid @RequestBody LabPackagePriceRequest request) {
        return ResponseEntity.ok(ApiResponse.success(service.preview(request), "Review package price preview before publication", null));
    }
    @PostMapping("/operations/{id}/publish")
    @io.swagger.v3.oas.annotations.Operation(summary = "Confirm and publish package preview", description = "Revalidates scope, composition and base price; retries return the existing immutable version. Requires HOSPITAL_OWNER.")
    public Object publish(@PathVariable UUID id) { return ApiResponse.success(service.publishPreview(id),"Laboratory package price published",null); }
    @GetMapping("/catalog")
    public Object definitions(@RequestParam(required=false) UUID branchId,@RequestParam(required=false) String search) {
        return ApiResponse.success(service.definitions(branchId,search),"Laboratory packages and effective prices",null);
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
