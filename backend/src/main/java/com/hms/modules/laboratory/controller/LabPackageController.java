package com.hms.modules.laboratory.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.laboratory.dto.request.LabPackageCompositionRequest;
import com.hms.modules.laboratory.dto.request.LabPackageRequest;
import com.hms.modules.laboratory.dto.response.LabPackageCompositionResponse;
import com.hms.modules.laboratory.dto.response.LabPackageResponse;
import com.hms.modules.laboratory.service.LabPackageService;
import java.util.UUID;

@io.swagger.v3.oas.annotations.tags.Tag(name = "Laboratory")
@RestController
@RequestMapping({"/api/v1/laboratory/packages", "/api/v1/lab/packages"})
public class LabPackageController {

    private final LabPackageService service;

    public LabPackageController(LabPackageService service) {
        this.service = service;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "list Lab Packages", description = "list Lab Packages. Requires HOSPITAL_ADMIN and organization scope.")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<LabPackageResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.list(status, page, size), "Laboratory packages retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "get Lab Package", description = "get Lab Package. Requires HOSPITAL_ADMIN and organization scope.")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<LabPackageResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.get(id), "Laboratory package retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "create Lab Package", description = "create Lab Package with initial composition. Requires HOSPITAL_ADMIN.")
    @PostMapping
    public ResponseEntity<ApiResponse<LabPackageResponse>> create(
            @Valid @RequestBody LabPackageCreateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request.packageRequest(), request.composition()), "Laboratory package created", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "update Lab Package metadata", description = "update Lab Package metadata. Requires HOSPITAL_ADMIN.")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<LabPackageResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody LabPackageRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.update(id, request), "Laboratory package updated", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "update Lab Package status", description = "activate/deactivate Lab Package. Requires HOSPITAL_ADMIN.")
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<LabPackageResponse>> setStatus(
            @PathVariable UUID id,
            @RequestParam String status,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.setStatus(id, status), "Laboratory package status updated", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "get Lab Package composition", description = "get the current composition of a package. Requires HOSPITAL_ADMIN.")
    @GetMapping("/{id}/composition")
    public ResponseEntity<ApiResponse<LabPackageCompositionResponse>> composition(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.getComposition(id), "Package composition retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "select included tests", description = "create a new composition version for the package. Requires HOSPITAL_ADMIN.")
    @PostMapping("/{id}/composition")
    public ResponseEntity<ApiResponse<LabPackageCompositionResponse>> selectIncludedTests(
            @PathVariable UUID id,
            @Valid @RequestBody LabPackageCompositionRequest composition,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.selectIncludedTests(id, composition), "Package composition updated", requestId));
    }

    public record LabPackageCreateRequest(LabPackageRequest packageRequest, LabPackageCompositionRequest composition) { }
}
