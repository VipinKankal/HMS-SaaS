package com.hms.modules.doctor.controller;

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
import com.hms.modules.doctor.dto.request.DoctorProfileRequest;
import com.hms.modules.doctor.dto.request.DoctorStatusUpdateRequest;
import com.hms.modules.doctor.dto.response.DoctorBookingOptionResponse;
import com.hms.modules.doctor.dto.response.DoctorProfileResponse;
import com.hms.modules.doctor.service.DoctorProfileService;
@RestController
@RequestMapping("/api/v1/doctors")
public class DoctorProfileController {

    private final DoctorProfileService service;

    public DoctorProfileController(DoctorProfileService service) {
        this.service = service;
    }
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
    @GetMapping("/booking-options")
    public ResponseEntity<ApiResponse<java.util.List<DoctorBookingOptionResponse>>> bookingOptions(
            @RequestParam(required = false) UUID departmentId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.bookingOptions(departmentId), "Booking doctors retrieved", requestId));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<DoctorProfileResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Doctor retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<DoctorProfileResponse>> create(
            @Valid @RequestBody DoctorProfileRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Doctor created", requestId));
    }
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<DoctorProfileResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody DoctorProfileRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Doctor updated", requestId));
    }
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<DoctorProfileResponse>> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody DoctorStatusUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.updateStatus(id, request.status()), "Doctor status updated", requestId));
    }
}
