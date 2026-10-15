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
import com.hms.patient.dto.request.PatientConsentRequest;
import com.hms.patient.dto.response.PatientConsentResponse;
import com.hms.patient.service.PatientConsentService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
@RestController
@RequestMapping("/api/v1/patients/{patientId}/consents")
public class PatientConsentController {

    private final PatientConsentService service;

    public PatientConsentController(PatientConsentService service) {
        this.service = service;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "list Patient Consent", description = "list Patient Consent. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<PatientConsentResponse>>> list(
            @PathVariable UUID patientId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(patientId, page, size), "Patient consents retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "create Patient Consent", description = "create Patient Consent. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
    @PostMapping
    public ResponseEntity<ApiResponse<PatientConsentResponse>> create(
            @PathVariable UUID patientId,
            @Valid @RequestBody PatientConsentRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(patientId, request), "Patient consent created", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "revoke Patient Consent", description = "revoke Patient Consent. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
    @PostMapping("/{consentId}/revoke")
    public ResponseEntity<ApiResponse<PatientConsentResponse>> revoke(
            @PathVariable UUID patientId,
            @PathVariable UUID consentId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.revoke(patientId, consentId), "Patient consent revoked", requestId));
    }
}
