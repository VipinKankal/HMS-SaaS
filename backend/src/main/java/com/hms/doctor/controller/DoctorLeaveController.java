package com.hms.doctor.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.doctor.dto.request.DoctorLeaveRequest;
import com.hms.doctor.dto.response.DoctorLeaveResponse;
import com.hms.doctor.service.DoctorLeaveService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
@RestController
@RequestMapping("/api/v1/doctors/{doctorId}/leaves")
public class DoctorLeaveController {

    private final DoctorLeaveService service;

    public DoctorLeaveController(DoctorLeaveService service) {
        this.service = service;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "list Doctor Leave", description = "list Doctor Leave. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<DoctorLeaveResponse>>> list(
            @PathVariable UUID doctorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByDoctor(doctorId, page, size), "Leaves retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "create Doctor Leave", description = "create Doctor Leave. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
    @PostMapping
    public ResponseEntity<ApiResponse<DoctorLeaveResponse>> create(
            @PathVariable UUID doctorId,
            @Valid @RequestBody DoctorLeaveRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(doctorId, request), "Leave created", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "delete Doctor Leave", description = "delete Doctor Leave. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Completed without a response body")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
    @DeleteMapping("/{leaveId}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID doctorId,
            @PathVariable UUID leaveId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        service.delete(doctorId, leaveId);
        return ResponseEntity.noContent().build();
    }
}
