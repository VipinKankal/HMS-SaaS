package com.hms.modules.ipd.controller;


import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.ipd.dto.request.WardRequest;
import com.hms.modules.ipd.dto.request.ConfigurationStatusRequest;
import com.hms.modules.ipd.dto.request.CatalogRemovalRequest;
import com.hms.modules.ipd.dto.response.CatalogDependencyResponse;
import com.hms.modules.ipd.dto.response.WardResponse;
import com.hms.modules.ipd.service.WardService;
@RestController
@RequestMapping("/api/v1/wards")
public class WardController {

    private final WardService service;

    public WardController(WardService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<WardResponse>>> list(
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(branchId, status, page, size), "Wards retrieved", requestId));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<WardResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Ward retrieved", requestId));
    }
    @GetMapping("/{id}/dependencies")
    public ResponseEntity<ApiResponse<CatalogDependencyResponse>> dependencies(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.dependencies(id), "Ward dependencies retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<WardResponse>> create(
            @Valid @RequestBody WardRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Ward created", requestId));
    }
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<WardResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody WardRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Ward updated", requestId));
    }
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<WardResponse>> changeStatus(
            @PathVariable UUID id,
            @Valid @RequestBody ConfigurationStatusRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.changeStatus(id, request.status(), request.reason()), "Ward status updated", requestId));
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<WardResponse>> delete(
            @PathVariable UUID id,
            @Valid @RequestBody CatalogRemovalRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.delete(id, request.reason()), "Ward removed", requestId));
    }
    @DeleteMapping("/{id}/permanent")
    public ResponseEntity<Void> hardDelete(
            @PathVariable UUID id) {
        service.hardDelete(id);
        return ResponseEntity.noContent().build();
    }
}
