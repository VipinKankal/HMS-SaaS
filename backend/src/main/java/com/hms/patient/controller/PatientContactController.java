package com.hms.patient.controller;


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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.patient.dto.request.PatientContactRequest;
import com.hms.patient.dto.response.PatientContactResponse;
import com.hms.patient.service.PatientContactService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
@RestController
@RequestMapping("/api/v1/patients/{patientId}/contacts")
public class PatientContactController {

    private final PatientContactService service;

    public PatientContactController(PatientContactService service) {
        this.service = service;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "list Patient Contact", description = "list Patient Contact. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<PatientContactResponse>>> list(
            @PathVariable UUID patientId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(patientId, page, size), "Patient contacts retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "create Patient Contact", description = "create Patient Contact. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
    @PostMapping
    public ResponseEntity<ApiResponse<PatientContactResponse>> create(
            @PathVariable UUID patientId,
            @Valid @RequestBody PatientContactRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(patientId, request), "Patient contact created", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "update Patient Contact", description = "update Patient Contact. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
    @PutMapping("/{contactId}")
    public ResponseEntity<ApiResponse<PatientContactResponse>> update(
            @PathVariable UUID patientId,
            @PathVariable UUID contactId,
            @Valid @RequestBody PatientContactRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(patientId, contactId, request), "Patient contact updated", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "delete Patient Contact", description = "delete Patient Contact. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "05 Doctor - Patient Management")
    @DeleteMapping("/{contactId}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable UUID patientId,
            @PathVariable UUID contactId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        service.delete(patientId, contactId);
        return ResponseEntity.ok(ApiResponse.success(null, "Patient contact deleted", requestId));
    }
}
