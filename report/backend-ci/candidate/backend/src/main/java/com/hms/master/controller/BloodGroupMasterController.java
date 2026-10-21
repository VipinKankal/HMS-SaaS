package com.hms.modules.master.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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
import com.hms.modules.master.dto.request.BloodGroupMasterRequest;
import com.hms.modules.master.dto.response.BloodGroupMasterResponse;
import com.hms.modules.master.service.BloodGroupMasterService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Master Data")
@RestController
@RequestMapping("/api/v1/blood-group-masters")
public class BloodGroupMasterController {

    private final BloodGroupMasterService service;

    public BloodGroupMasterController(BloodGroupMasterService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Blood Group Master", description = "list Blood Group Master. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<BloodGroupMasterResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Blood group masters retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Blood Group Master", description = "get Blood Group Master. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BloodGroupMasterResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Blood group master retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Blood Group Master", description = "create Blood Group Master. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<BloodGroupMasterResponse>> create(
            @Valid @RequestBody BloodGroupMasterRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Blood group master created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "update Blood Group Master", description = "update Blood Group Master. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<BloodGroupMasterResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody BloodGroupMasterRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Blood group master updated", requestId));
    }
}
