package com.hms.modules.doctor.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.doctor.dto.request.DoctorLeaveRequest;
import com.hms.modules.doctor.dto.response.DoctorLeaveResponse;
import com.hms.modules.doctor.service.DoctorLeaveService;
@RestController
@RequestMapping("/api/v1/doctors/{doctorId}/leaves")
public class DoctorLeaveController {

    private final DoctorLeaveService service;

    public DoctorLeaveController(DoctorLeaveService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<DoctorLeaveResponse>>> list(
            @PathVariable UUID doctorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByDoctor(doctorId, page, size), "Leaves retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<DoctorLeaveResponse>> create(
            @PathVariable UUID doctorId,
            @Valid @RequestBody DoctorLeaveRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(doctorId, request), "Leave created", requestId));
    }
    @DeleteMapping("/{leaveId}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID doctorId,
            @PathVariable UUID leaveId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        service.delete(doctorId, leaveId);
        return ResponseEntity.noContent().build();
    }
}
