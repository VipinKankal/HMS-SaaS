package com.hms.appointment.controller;


import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import com.hms.appointment.dto.request.AppointmentTypeRequest;
import com.hms.appointment.dto.response.AppointmentTypeResponse;
import com.hms.appointment.service.AppointmentTypeService;
import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
@io.swagger.v3.oas.annotations.tags.Tag(name = "03 Receptionist - Appointment Management")
@RestController
@RequestMapping("/api/v1/appointment-types")
public class AppointmentTypeController {

    private final AppointmentTypeService service;

    public AppointmentTypeController(AppointmentTypeService service) {
        this.service = service;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "list Appointment Type", description = "list Appointment Type. Service authorization checks include APPOINTMENT_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "03 Receptionist - Appointment Management")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AppointmentTypeResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Appointment types retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "get Appointment Type", description = "get Appointment Type. Service authorization checks include APPOINTMENT_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "03 Receptionist - Appointment Management")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AppointmentTypeResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Appointment type retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "create Appointment Type", description = "create Appointment Type. Service authorization checks include APPOINTMENT_TYPE_MANAGE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "07 Admin - Master Data Management")
    @PostMapping
    public ResponseEntity<ApiResponse<AppointmentTypeResponse>> create(
            @Valid @RequestBody AppointmentTypeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Appointment type created", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "update Appointment Type", description = "update Appointment Type. Service authorization checks include APPOINTMENT_TYPE_MANAGE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "07 Admin - Master Data Management")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AppointmentTypeResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody AppointmentTypeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Appointment type updated", requestId));
    }
}
