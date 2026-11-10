package com.hms.modules.doctor.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.doctor.dto.request.DoctorScheduleRequest;
import com.hms.modules.doctor.dto.response.DoctorScheduleResponse;
import com.hms.modules.doctor.service.DoctorScheduleService;
@RestController
@RequestMapping("/api/v1/doctors/{doctorId}/schedules")
public class DoctorScheduleController {

    private final DoctorScheduleService service;

    public DoctorScheduleController(DoctorScheduleService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<DoctorScheduleResponse>>> list(
            @PathVariable UUID doctorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByDoctor(doctorId, page, size), "Schedules retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<DoctorScheduleResponse>> create(
            @PathVariable UUID doctorId,
            @Valid @RequestBody DoctorScheduleRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(doctorId, request), "Schedule created", requestId));
    }
    @PutMapping("/{scheduleId}")
    public ResponseEntity<ApiResponse<DoctorScheduleResponse>> update(
            @PathVariable UUID doctorId,
            @PathVariable UUID scheduleId,
            @Valid @RequestBody DoctorScheduleRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(doctorId, scheduleId, request), "Schedule updated", requestId));
    }
    @DeleteMapping("/{scheduleId}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID doctorId,
            @PathVariable UUID scheduleId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        service.delete(doctorId, scheduleId);
        return ResponseEntity.noContent().build();
    }
}
