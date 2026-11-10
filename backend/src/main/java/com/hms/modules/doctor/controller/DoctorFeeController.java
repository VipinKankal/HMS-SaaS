package com.hms.modules.doctor.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.doctor.dto.request.DoctorFeeRequest;
import com.hms.modules.doctor.dto.request.DoctorFeeStatusUpdateRequest;
import com.hms.modules.doctor.dto.response.DoctorFeeResponse;
import com.hms.modules.doctor.service.DoctorFeeService;
@RestController
@RequestMapping("/api/v1/doctors/{doctorId}/fees")
public class DoctorFeeController {

    private final DoctorFeeService service;

    public DoctorFeeController(DoctorFeeService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<DoctorFeeResponse>>> list(
            @PathVariable UUID doctorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByDoctor(doctorId, page, size), "Fees retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<DoctorFeeResponse>> create(
            @PathVariable UUID doctorId,
            @Valid @RequestBody DoctorFeeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(doctorId, request), "Fee created", requestId));
    }
    @PutMapping("/{feeId}")
    public ResponseEntity<ApiResponse<DoctorFeeResponse>> update(
            @PathVariable UUID doctorId,
            @PathVariable UUID feeId,
            @Valid @RequestBody DoctorFeeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(doctorId, feeId, request), "Fee updated", requestId));
    }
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
