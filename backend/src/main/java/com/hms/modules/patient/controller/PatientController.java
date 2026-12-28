package com.hms.modules.patient.controller;


import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.patient.dto.request.PatientRequest;
import com.hms.modules.patient.dto.response.PatientResponse;
import com.hms.modules.patient.dto.response.PatientDirectoryResponse;
import com.hms.modules.patient.service.PatientService;
@RestController
@RequestMapping("/api/v1/patients")
public class PatientController {

    private final PatientService service;

    public PatientController(PatientService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PatientDirectoryResponse>> list(
            @RequestParam(required = false) String q,
            @RequestParam(name = "search", required = false) String search,
            @RequestParam(required = false) String uhid,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) UUID genderId,
            @RequestParam(required = false) LocalDate dateOfBirth,
            @RequestParam(required = false) String registrationMode,
            @RequestParam(name = "sort", required = false) List<String> sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        String effectiveQuery = q != null && !q.isBlank() ? q : search;
        return ResponseEntity.ok(ApiResponse.success(
                service.listDirectory(effectiveQuery, uhid, status, genderId, dateOfBirth, registrationMode, page, size, sort),
                "Patients retrieved", requestId));
    }
    @GetMapping("/{patientId}")
    public ResponseEntity<ApiResponse<PatientResponse>> get(
            @PathVariable UUID patientId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(patientId), "Patient retrieved", requestId));
    }

    @GetMapping("/registration-context")
    public ResponseEntity<ApiResponse<java.util.Map<String, String>>> registrationContext(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                java.util.Map.of("timezone", service.registrationTimeZone()),
                "Patient registration context retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<PatientResponse>> create(
            @Valid @RequestBody PatientRequest request,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request, idempotencyKey), "Patient created", requestId));
    }
    @GetMapping("/duplicate-mobile")
    public ResponseEntity<ApiResponse<Boolean>> hasDuplicateMobile(
            @RequestParam String mobileNumber,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.hasDuplicateMobile(mobileNumber), "Mobile duplicate check completed", requestId));
    }
    @PutMapping("/{patientId}")
    public ResponseEntity<ApiResponse<PatientResponse>> update(
            @PathVariable UUID patientId,
            @Valid @RequestBody PatientRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(patientId, request), "Patient updated", requestId));
    }
    @PatchMapping("/{patientId}/archive")
    public ResponseEntity<ApiResponse<PatientResponse>> archive(
            @PathVariable UUID patientId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.archive(patientId), "Patient archived", requestId));
    }
}
