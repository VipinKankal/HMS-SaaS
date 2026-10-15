package com.hms.patient.controller;


import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.patient.dto.request.PatientVitalRequest;
import com.hms.patient.dto.response.PatientVitalResponse;
import com.hms.patient.service.PatientVitalService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
@RestController
@RequestMapping("/api/v1/patients/{patientId}/vitals")
public class PatientVitalController {

    private final PatientVitalService service;

    public PatientVitalController(PatientVitalService service) {
        this.service = service;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "list Patient Vital", description = "list Patient Vital. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<PatientVitalResponse>>> list(
            @PathVariable UUID patientId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByPatient(patientId, page, size), "Patient vitals retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "record Patient Vital", description = "record Patient Vital. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
    @PostMapping
    public ResponseEntity<ApiResponse<PatientVitalResponse>> record(
            @PathVariable UUID patientId,
            @Valid @RequestBody PatientVitalRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.record(patientId, request), "Patient vitals recorded", requestId));
    }
}
