package com.hms.doctor.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.doctor.dto.request.DoctorScheduleRequest;
import com.hms.doctor.dto.response.DoctorScheduleResponse;
import com.hms.doctor.service.DoctorScheduleService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
@RestController
@RequestMapping("/api/v1/doctors/{doctorId}/schedules")
public class DoctorScheduleController {

    private final DoctorScheduleService service;

    public DoctorScheduleController(DoctorScheduleService service) {
        this.service = service;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "list Doctor Schedule", description = "list Doctor Schedule. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<DoctorScheduleResponse>>> list(
            @PathVariable UUID doctorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByDoctor(doctorId, page, size), "Schedules retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "create Doctor Schedule", description = "create Doctor Schedule. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
    @PostMapping
    public ResponseEntity<ApiResponse<DoctorScheduleResponse>> create(
            @PathVariable UUID doctorId,
            @Valid @RequestBody DoctorScheduleRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(doctorId, request), "Schedule created", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "update Doctor Schedule", description = "update Doctor Schedule. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
    @PutMapping("/{scheduleId}")
    public ResponseEntity<ApiResponse<DoctorScheduleResponse>> update(
            @PathVariable UUID doctorId,
            @PathVariable UUID scheduleId,
            @Valid @RequestBody DoctorScheduleRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(doctorId, scheduleId, request), "Schedule updated", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "delete Doctor Schedule", description = "delete Doctor Schedule. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Completed without a response body")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
    @DeleteMapping("/{scheduleId}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID doctorId,
            @PathVariable UUID scheduleId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        service.delete(doctorId, scheduleId);
        return ResponseEntity.noContent().build();
    }
}
