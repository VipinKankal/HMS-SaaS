package com.hms.doctor.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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
import com.hms.doctor.dto.request.DoctorProfileRequest;
import com.hms.doctor.dto.request.DoctorStatusUpdateRequest;
import com.hms.doctor.dto.response.DoctorProfileResponse;
import com.hms.doctor.service.DoctorProfileService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
@RestController
@RequestMapping("/api/v1/doctors")
public class DoctorProfileController {

    private final DoctorProfileService service;

    public DoctorProfileController(DoctorProfileService service) {
        this.service = service;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "list Doctor Profile", description = "list Doctor Profile. Service authorization checks include DOCTOR_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<DoctorProfileResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String specialization,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, specialization, page, size), "Doctors retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "get Doctor Profile", description = "get Doctor Profile. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<DoctorProfileResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Doctor retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "create Doctor Profile", description = "create Doctor Profile. Service authorization checks include DOCTOR_CREATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
    @PostMapping
    public ResponseEntity<ApiResponse<DoctorProfileResponse>> create(
            @Valid @RequestBody DoctorProfileRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Doctor created", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "update Doctor Profile", description = "update Doctor Profile. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<DoctorProfileResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody DoctorProfileRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Doctor updated", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "update Status Doctor Profile", description = "update Status Doctor Profile. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<DoctorProfileResponse>> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody DoctorStatusUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.updateStatus(id, request.status()), "Doctor status updated", requestId));
    }
}