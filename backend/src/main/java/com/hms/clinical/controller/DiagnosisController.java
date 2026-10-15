package com.hms.clinical.controller;


import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import com.hms.clinical.dto.request.DiagnosisRequest;
import com.hms.clinical.dto.response.DiagnosisResponse;
import com.hms.clinical.service.DiagnosisService;
import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
@io.swagger.v3.oas.annotations.tags.Tag(name = "06 Doctor - Consultation")
@RestController
@RequestMapping("/api/v1")
public class DiagnosisController {

    private final DiagnosisService service;

    public DiagnosisController(DiagnosisService service) {
        this.service = service;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "list Diagnosis", description = "list Diagnosis. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "06 Doctor - Consultation")
    @GetMapping({"/opd-visits/{visitId}/diagnoses", "/opd/visits/{visitId}/diagnoses"})
    public ResponseEntity<ApiResponse<List<DiagnosisResponse>>> list(
            @PathVariable UUID visitId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByVisit(visitId), "Diagnoses retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "create Diagnosis", description = "create Diagnosis. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "06 Doctor - Consultation")
    @PostMapping({"/opd-visits/{visitId}/diagnoses", "/opd/visits/{visitId}/diagnoses"})
    public ResponseEntity<ApiResponse<DiagnosisResponse>> create(
            @PathVariable UUID visitId,
            @Valid @RequestBody DiagnosisRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(visitId, request), "Diagnosis created", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "update Diagnosis", description = "update Diagnosis. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "06 Doctor - Consultation")
    @PutMapping("/diagnoses/{diagnosisId}")
    public ResponseEntity<ApiResponse<DiagnosisResponse>> update(
            @PathVariable UUID diagnosisId,
            @Valid @RequestBody DiagnosisRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(diagnosisId, request), "Diagnosis updated", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "delete Diagnosis", description = "delete Diagnosis. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "06 Doctor - Consultation")
    @DeleteMapping("/diagnoses/{diagnosisId}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable UUID diagnosisId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        service.delete(diagnosisId);
        return ResponseEntity.ok(ApiResponse.success(null, "Diagnosis deleted", requestId));
    }
}