package com.hms.modules.ipd.controller;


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
import com.hms.modules.ipd.dto.request.AdmissionTypeRequest;
import com.hms.modules.ipd.dto.response.AdmissionTypeResponse;
import com.hms.modules.ipd.service.AdmissionTypeService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Inpatient Care")
@RestController
@RequestMapping("/api/v1/admission-types")
public class AdmissionTypeController {

    private final AdmissionTypeService service;

    public AdmissionTypeController(AdmissionTypeService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Admission Type", description = "list Admission Type. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AdmissionTypeResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Admission types retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Admission Type", description = "get Admission Type. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AdmissionTypeResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Admission type retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Admission Type", description = "create Admission Type. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<AdmissionTypeResponse>> create(
            @Valid @RequestBody AdmissionTypeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Admission type created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "update Admission Type", description = "update Admission Type. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AdmissionTypeResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody AdmissionTypeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Admission type updated", requestId));
    }
}
