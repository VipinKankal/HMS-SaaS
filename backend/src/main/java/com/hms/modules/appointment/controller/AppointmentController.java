package com.hms.modules.appointment.controller;


import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import com.hms.modules.appointment.dto.request.AppointmentRequest;
import com.hms.modules.appointment.dto.request.AppointmentMixedPaymentRequest;
import com.hms.modules.appointment.dto.request.AppointmentStatusUpdateRequest;
import com.hms.modules.appointment.dto.response.AppointmentResponse;
import com.hms.modules.appointment.dto.response.AppointmentBookingContextResponse;
import com.hms.modules.appointment.dto.response.AppointmentMixedPaymentResponse;
import com.hms.modules.appointment.dto.response.AppointmentPaymentHistoryResponse;
import com.hms.modules.appointment.dto.response.ConsultationFeeResponse;
import com.hms.modules.appointment.service.AppointmentBillingService;
import com.hms.modules.appointment.service.AppointmentService;
import com.hms.modules.patientbilling.dto.request.PatientPaymentRequest;
import com.hms.modules.patientbilling.dto.response.PatientPaymentResponse;
import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.common.idempotency.IdempotencyService;

import java.util.List;
@RestController
@RequestMapping("/api/v1/appointments")
public class AppointmentController {

    private final AppointmentService service;
    private final AppointmentBillingService billingService;
    private final IdempotencyService idempotency;

    public AppointmentController(
            AppointmentService service,
            AppointmentBillingService billingService,
            IdempotencyService idempotency) {
        this.service = service;
        this.billingService = billingService;
        this.idempotency = idempotency;
    }
    @GetMapping("/context/booking")
    public ResponseEntity<ApiResponse<AppointmentBookingContextResponse>> bookingContext(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.bookingContext(), "Appointment booking context retrieved", requestId));
    }

    @GetMapping("/consultation-fee")
    public ResponseEntity<ApiResponse<ConsultationFeeResponse>> consultationFee(
            @RequestParam UUID doctorId,
            @RequestParam UUID appointmentTypeId,
            @RequestParam(required = false) UUID patientId,
            @RequestParam(required = false) java.time.Instant scheduledAt,
            @RequestParam(required = false) java.time.LocalDate appointmentDate,
            @RequestParam(required = false) java.time.LocalTime appointmentTime,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        ConsultationFeeResponse response = appointmentDate != null || appointmentTime != null
                ? service.consultationFeeForLocalDateTime(
                        doctorId, appointmentTypeId, patientId, appointmentDate, appointmentTime)
                : service.consultationFee(doctorId, appointmentTypeId, patientId, scheduledAt);
        return ResponseEntity.ok(ApiResponse.success(
                response, "Consultation fee retrieved", requestId));
    }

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
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AppointmentResponse>>> list(
            @RequestParam(required = false) UUID doctorId,
            @RequestParam(required = false) UUID patientId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String consultationType,
            @RequestParam(required = false) String date,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(doctorId, patientId, status, date, from, to, page, size, q, consultationType),
                "Appointments retrieved", requestId));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AppointmentResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Appointment retrieved", requestId));
    }

    @PostMapping("/{id}/payments")
    public ResponseEntity<ApiResponse<PatientPaymentResponse>> collectPayment(
            @PathVariable UUID id,
            @Valid @RequestBody PatientPaymentRequest request,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        PatientPaymentResponse response = idempotency.execute(
                idempotencyKey, "APPOINTMENT_PAYMENT:" + id, "PATIENT_PAYMENT_CREATE",
                request, PatientPaymentResponse.class, () -> billingService.collectPayment(id, request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                response, "Appointment payment recorded", requestId));
    }

    @PostMapping("/{id}/payments/mixed")
    public ResponseEntity<ApiResponse<AppointmentMixedPaymentResponse>> collectMixedPayment(
            @PathVariable UUID id,
            @Valid @RequestBody AppointmentMixedPaymentRequest request,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        AppointmentMixedPaymentResponse response = idempotency.execute(
                idempotencyKey, "APPOINTMENT_MIXED_PAYMENT:" + id, "PATIENT_PAYMENT_CREATE",
                request, AppointmentMixedPaymentResponse.class,
                () -> billingService.collectMixedPayment(id, request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                response, "Appointment mixed payment recorded", requestId));
    }

    @GetMapping("/{id}/payments")
    public ResponseEntity<ApiResponse<List<AppointmentPaymentHistoryResponse>>> paymentHistory(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                billingService.paymentHistory(id), "Appointment payment history retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<AppointmentResponse>> create(
            @Valid @RequestBody AppointmentRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Appointment created", requestId));
    }
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AppointmentResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody AppointmentRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Appointment updated", requestId));
    }
    @PostMapping("/{id}/status")
    public ResponseEntity<ApiResponse<AppointmentResponse>> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody AppointmentStatusUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.updateStatusFromApi(id, request.status()), "Appointment status updated", requestId));
    }
    @PostMapping("/{id}/confirm")
    public ResponseEntity<ApiResponse<AppointmentResponse>> confirm(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.confirm(id), "Appointment confirmed", requestId));
    }
    @PostMapping("/{id}/check-in")
    public ResponseEntity<ApiResponse<AppointmentResponse>> checkIn(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.checkIn(id), "Appointment checked in", requestId));
    }
    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<AppointmentResponse>> cancel(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.cancel(id), "Appointment cancelled", requestId));
    }
    @PostMapping("/{id}/no-show")
    public ResponseEntity<ApiResponse<AppointmentResponse>> noShow(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.noShow(id), "Appointment marked no-show", requestId));
    }
    @PostMapping("/{id}/complete")
    public ResponseEntity<ApiResponse<AppointmentResponse>> complete(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.complete(id), "Appointment completed", requestId));
    }
}
