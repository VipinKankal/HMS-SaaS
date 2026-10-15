package com.hms.doctor.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.doctor.dto.request.DoctorFeeRequest;
import com.hms.doctor.dto.request.DoctorFeeStatusUpdateRequest;
import com.hms.doctor.dto.response.DoctorFeeResponse;
import com.hms.doctor.service.DoctorFeeService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
@RestController
@RequestMapping("/api/v1/doctors/{doctorId}/fees")
public class DoctorFeeController {

    private final DoctorFeeService service;

    public DoctorFeeController(DoctorFeeService service) {
        this.service = service;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "list Doctor Fee", description = "list Doctor Fee. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<DoctorFeeResponse>>> list(
            @PathVariable UUID doctorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByDoctor(doctorId, page, size), "Fees retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "create Doctor Fee", description = "create Doctor Fee. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
    @PostMapping
    public ResponseEntity<ApiResponse<DoctorFeeResponse>> create(
            @PathVariable UUID doctorId,
            @Valid @RequestBody DoctorFeeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(doctorId, request), "Fee created", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "update Doctor Fee", description = "update Doctor Fee. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
    @PutMapping("/{feeId}")
    public ResponseEntity<ApiResponse<DoctorFeeResponse>> update(
            @PathVariable UUID doctorId,
            @PathVariable UUID feeId,
            @Valid @RequestBody DoctorFeeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(doctorId, feeId, request), "Fee updated", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "update Status Doctor Fee", description = "update Status Doctor Fee. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
    @PatchMapping("/{feeId}/status")
    public ResponseEntity<ApiResponse<DoctorFeeResponse>> updateStatus(
            @PathVariable UUID doctorId,
            @PathVariable UUID feeId,
            @Valid @RequestBody DoctorFeeStatusUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.updateStatus(doctorId, feeId, request.status()), "Fee status updated", requestId));
    }
}
