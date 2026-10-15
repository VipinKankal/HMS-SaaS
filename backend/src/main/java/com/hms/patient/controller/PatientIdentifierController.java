package com.hms.patient.controller;


import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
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
import com.hms.patient.dto.request.PatientIdentifierRequest;
import com.hms.patient.dto.response.PatientIdentifierResponse;
import com.hms.patient.service.PatientIdentifierService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
@RestController
@RequestMapping("/api/v1/patients/{patientId}/identifiers")
public class PatientIdentifierController {

    private final PatientIdentifierService service;

    public PatientIdentifierController(PatientIdentifierService service) {
        this.service = service;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "list Patient Identifier", description = "list Patient Identifier. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<PatientIdentifierResponse>>> list(
            @PathVariable UUID patientId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(patientId, page, size), "Patient identifiers retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "create Patient Identifier", description = "create Patient Identifier. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
    @PostMapping
    public ResponseEntity<ApiResponse<PatientIdentifierResponse>> create(
            @PathVariable UUID patientId,
            @Valid @RequestBody PatientIdentifierRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(patientId, request), "Patient identifier created", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "delete Patient Identifier", description = "delete Patient Identifier. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
    @DeleteMapping("/{identifierId}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable UUID patientId,
            @PathVariable UUID identifierId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        service.delete(patientId, identifierId);
        return ResponseEntity.ok(ApiResponse.success(null, "Patient identifier deleted", requestId));
    }
}
