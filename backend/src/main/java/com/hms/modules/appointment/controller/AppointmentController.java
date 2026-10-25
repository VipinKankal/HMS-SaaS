package com.hms.modules.appointment.controller;


import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import com.hms.modules.appointment.dto.request.AppointmentRequest;
import com.hms.modules.appointment.dto.request.AppointmentStatusUpdateRequest;
import com.hms.modules.appointment.dto.response.AppointmentResponse;
import com.hms.modules.appointment.dto.response.ConsultationFeeResponse;
import com.hms.modules.appointment.service.AppointmentService;
import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Appointments")
@RestController
@RequestMapping("/api/v1/appointments")
public class AppointmentController {

    private final AppointmentService service;

    public AppointmentController(AppointmentService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "consultation Fee Appointment", description = "consultation Fee Appointment. Service authorization checks include APPOINTMENT_CREATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/consultation-fee")
    public ResponseEntity<ApiResponse<ConsultationFeeResponse>> consultationFee(
            @RequestParam UUID doctorId,
            @RequestParam UUID appointmentTypeId,
            @RequestParam(required = false) UUID patientId,
            @RequestParam(required = false) java.time.Instant scheduledAt,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.consultationFee(doctorId, appointmentTypeId,patientId,scheduledAt), "Consultation fee retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "available Slots Appointment", description = "available Slots Appointment. Service authorization checks include APPOINTMENT_CREATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/available-slots")
    public ResponseEntity<ApiResponse<java.util.List<com.hms.modules.appointment.dto.response.AvailableAppointmentSlotResponse>>> availableSlots(
            @RequestParam UUID doctorId,
            @RequestParam UUID departmentId,
            @RequestParam String date,
            @RequestParam(defaultValue = "30") int durationMinutes,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.availableSlots(doctorId, departmentId, java.time.LocalDate.parse(date), durationMinutes),
                "Available appointment slots retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Appointment", description = "list Appointment. Service authorization checks include APPOINTMENT_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AppointmentResponse>>> list(
            @RequestParam(required = false) UUID doctorId,
            @RequestParam(required = false) UUID patientId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String date,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(doctorId, patientId, status, date, from, to, page, size), "Appointments retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Appointment", description = "get Appointment. Service authorization checks include APPOINTMENT_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AppointmentResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Appointment retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Appointment", description = "create Appointment. Service authorization checks include APPOINTMENT_CREATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<AppointmentResponse>> create(
            @Valid @RequestBody AppointmentRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Appointment created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "update Appointment", description = "update Appointment. Service authorization checks include APPOINTMENT_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AppointmentResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody AppointmentRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Appointment updated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "update Status Appointment", description = "update Status Appointment. Service authorization checks include CANCELLED. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/status")
    public ResponseEntity<ApiResponse<AppointmentResponse>> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody AppointmentStatusUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.updateStatus(id, request.status()), "Appointment status updated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "confirm Appointment", description = "confirm Appointment. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/confirm")
    public ResponseEntity<ApiResponse<AppointmentResponse>> confirm(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.confirm(id), "Appointment confirmed", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "check In Appointment", description = "check In Appointment. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/check-in")
    public ResponseEntity<ApiResponse<AppointmentResponse>> checkIn(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.checkIn(id), "Appointment checked in", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "cancel Appointment", description = "cancel Appointment. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<AppointmentResponse>> cancel(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.cancel(id), "Appointment cancelled", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "no Show Appointment", description = "no Show Appointment. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/no-show")
    public ResponseEntity<ApiResponse<AppointmentResponse>> noShow(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.noShow(id), "Appointment marked no-show", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "complete Appointment", description = "complete Appointment. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/complete")
    public ResponseEntity<ApiResponse<AppointmentResponse>> complete(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.complete(id), "Appointment completed", requestId));
    }
}
