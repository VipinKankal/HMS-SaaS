package com.hms.patient.controller;


import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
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
import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.patient.PatientRequest;
import com.hms.patient.PatientResponse;
import com.hms.patient.service.PatientService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
@RestController
@RequestMapping("/api/v1/patients")
public class PatientController {

    private final PatientService service;

    public PatientController(PatientService service) {
        this.service = service;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "list Patient", description = "list Patient. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<PatientResponse>>> list(
            @RequestParam(required = false) String q,
            @RequestParam(name = "search", required = false) String search,
            @RequestParam(required = false) String uhid,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) UUID genderId,
            @RequestParam(required = false) LocalDate dateOfBirth,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        String effectiveQuery = q != null && !q.isBlank() ? q : search;
        return ResponseEntity.ok(ApiResponse.success(
                service.list(effectiveQuery, uhid, status, genderId, dateOfBirth, page, size),
                "Patients retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "get Patient", description = "get Patient. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
    @GetMapping("/{patientId}")
    public ResponseEntity<ApiResponse<PatientResponse>> get(
            @PathVariable UUID patientId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(patientId), "Patient retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "create Patient", description = "create Patient. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
    @PostMapping
    public ResponseEntity<ApiResponse<PatientResponse>> create(
            @Valid @RequestBody PatientRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Patient created", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "update Patient", description = "update Patient. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
    @PutMapping("/{patientId}")
    public ResponseEntity<ApiResponse<PatientResponse>> update(
            @PathVariable UUID patientId,
            @Valid @RequestBody PatientRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(patientId, request), "Patient updated", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "archive Patient", description = "archive Patient. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
    @PatchMapping("/{patientId}/archive")
    public ResponseEntity<ApiResponse<PatientResponse>> archive(
            @PathVariable UUID patientId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.archive(patientId), "Patient archived", requestId));
    }
}
