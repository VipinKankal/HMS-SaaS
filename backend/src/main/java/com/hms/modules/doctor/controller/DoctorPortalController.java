package com.hms.modules.doctor.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.appointment.dto.response.AppointmentResponse;
import com.hms.modules.doctor.dto.request.DoctorDiagnosticViewRequest;
import com.hms.modules.doctor.dto.response.DoctorPortalDashboardSummaryResponse;
import com.hms.modules.doctor.dto.response.DoctorPortalDiagnosticsPageResponse;
import com.hms.modules.doctor.dto.response.DoctorPortalPatientResponse;
import com.hms.modules.doctor.service.DoctorPortalService;

@RestController
@RequestMapping("/api/v1/doctor/portal")
public class DoctorPortalController {

    private final DoctorPortalService service;

    public DoctorPortalController(DoctorPortalService service) {
        this.service = service;
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<DoctorPortalDashboardSummaryResponse>> summary(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.dashboardSummary(), "Doctor dashboard summary retrieved", requestId));
    }

    @GetMapping("/appointments")
    public ResponseEntity<ApiResponse<PageResponse<AppointmentResponse>>> appointments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "7") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String consultationType,
            @RequestParam(required = false) String q,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listAppointments(page, size, status,
                        type == null ? consultationType : type, q),
                "Doctor appointments retrieved", requestId));
    }

    @GetMapping("/patients")
    public ResponseEntity<ApiResponse<PageResponse<DoctorPortalPatientResponse>>> patients(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "7") int size,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String status,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listPatients(page, size, q, status), "Assigned patients retrieved", requestId));
    }

    @GetMapping("/diagnostics")
    public ResponseEntity<ApiResponse<DoctorPortalDiagnosticsPageResponse>> diagnostics(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "7") int size,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String scope,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listDiagnosticsPage(page, size, department, q, scope),
                "Assigned patient diagnostic records retrieved", requestId));
    }

    @PostMapping("/diagnostics/view")
    public ResponseEntity<ApiResponse<Void>> recordDiagnosticView(
            @Valid @RequestBody DoctorDiagnosticViewRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        service.recordDiagnosticView(
                request.patientId(), request.reportId(), request.orderId(), request.department());
        return ResponseEntity.ok(ApiResponse.success(null, "Diagnostic report access recorded", requestId));
    }
}
