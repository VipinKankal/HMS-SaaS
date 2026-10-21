package com.hms.modules.clinical.controller;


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

import com.hms.modules.clinical.dto.request.DiagnosisMasterRequest;
import com.hms.modules.clinical.dto.response.DiagnosisMasterResponse;
import com.hms.modules.clinical.service.DiagnosisMasterService;
import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Clinical Care")
@RestController
@RequestMapping("/api/v1/diagnosis-masters")
public class DiagnosisMasterController {

    private final DiagnosisMasterService service;

    public DiagnosisMasterController(DiagnosisMasterService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Diagnosis Master", description = "list Diagnosis Master. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<DiagnosisMasterResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Diagnosis masters retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Diagnosis Master", description = "get Diagnosis Master. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<DiagnosisMasterResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Diagnosis master retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Diagnosis Master", description = "create Diagnosis Master. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<DiagnosisMasterResponse>> create(
            @Valid @RequestBody DiagnosisMasterRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Diagnosis master created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "update Diagnosis Master", description = "update Diagnosis Master. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<DiagnosisMasterResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody DiagnosisMasterRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Diagnosis master updated", requestId));
    }
}