package com.hms.modules.patientportal.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.patientportal.dto.request.PatientPortalLoginRequest;
import com.hms.modules.patientportal.dto.response.PortalLoginResponse;
import com.hms.modules.patientportal.entity.PortalSession;
import com.hms.modules.patientportal.PortalViews;
import com.hms.modules.patientportal.service.PatientPortalAuthService;
import com.hms.modules.patientportal.service.PatientPortalService;
@RestController
@RequestMapping("/api/v1/portal")
public class PatientPortalController {

    private final PatientPortalAuthService authService;
    private final PatientPortalService portalService;

    public PatientPortalController(PatientPortalAuthService authService,
                                   PatientPortalService portalService) {
        this.authService = authService;
        this.portalService = portalService;
    }
    @PostMapping("/auth/login")
    public ResponseEntity<ApiResponse<PortalLoginResponse>> login(
            @Valid @RequestBody PatientPortalLoginRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.OK).body(ApiResponse.success(
                authService.login(request), "Portal login successful", requestId));
    }
    @PostMapping("/auth/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.logout(authorization);
        return ResponseEntity.ok(ApiResponse.success(null, "Portal logout successful", requestId));
    }
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<PortalViews.Profile>> profile(
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        PortalSession session = authService.requireSession(authorization);
        return ResponseEntity.ok(ApiResponse.success(portalService.profile(session), "Profile retrieved", requestId));
    }
    @GetMapping("/appointments")
    public ResponseEntity<ApiResponse<PageResponse<PortalViews.Appointment>>> appointments(
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        PortalSession session = authService.requireSession(authorization);
        return ResponseEntity.ok(ApiResponse.success(
                portalService.appointments(session, page, size), "Appointments retrieved", requestId));
    }
    @GetMapping("/visits")
    public ResponseEntity<ApiResponse<PageResponse<PortalViews.Visit>>> visits(
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        PortalSession session = authService.requireSession(authorization);
        return ResponseEntity.ok(ApiResponse.success(
                portalService.visits(session, page, size), "Visits retrieved", requestId));
    }
    @GetMapping("/prescriptions")
    public ResponseEntity<ApiResponse<List<PortalViews.Prescription>>> prescriptions(
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        PortalSession session = authService.requireSession(authorization);
        return ResponseEntity.ok(ApiResponse.success(
                portalService.prescriptions(session), "Prescriptions retrieved", requestId));
    }
    @GetMapping("/lab-orders")
    public ResponseEntity<ApiResponse<PageResponse<PortalViews.LabOrder>>> labOrders(
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        PortalSession session = authService.requireSession(authorization);
        return ResponseEntity.ok(ApiResponse.success(
                portalService.labOrders(session, page, size), "Lab orders retrieved", requestId));
    }
    @GetMapping("/bills")
    public ResponseEntity<ApiResponse<PageResponse<PortalViews.Bill>>> bills(
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        PortalSession session = authService.requireSession(authorization);
        return ResponseEntity.ok(ApiResponse.success(
                portalService.bills(session, page, size), "Bills retrieved", requestId));
    }
    @GetMapping("/documents")
    public ResponseEntity<ApiResponse<List<PortalViews.Document>>> documents(
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        PortalSession session = authService.requireSession(authorization);
        return ResponseEntity.ok(ApiResponse.success(
                portalService.documents(session), "Documents retrieved", requestId));
    }
}
