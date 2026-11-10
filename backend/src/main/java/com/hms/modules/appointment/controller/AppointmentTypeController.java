package com.hms.modules.appointment.controller;


import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import com.hms.modules.appointment.dto.request.AppointmentTypeRequest;
import com.hms.modules.appointment.dto.response.AppointmentTypeResponse;
import com.hms.modules.appointment.service.AppointmentTypeService;
import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
@RestController
@RequestMapping("/api/v1/appointment-types")
public class AppointmentTypeController {

    private final AppointmentTypeService service;

    public AppointmentTypeController(AppointmentTypeService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AppointmentTypeResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Appointment types retrieved", requestId));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AppointmentTypeResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Appointment type retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<AppointmentTypeResponse>> create(
            @Valid @RequestBody AppointmentTypeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Appointment type created", requestId));
    }
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AppointmentTypeResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody AppointmentTypeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Appointment type updated", requestId));
    }
}
