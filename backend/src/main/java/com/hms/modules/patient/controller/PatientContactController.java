package com.hms.modules.patient.controller;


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
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.patient.dto.request.PatientContactRequest;
import com.hms.modules.patient.dto.response.PatientContactResponse;
import com.hms.modules.patient.service.PatientContactService;
@RestController
@RequestMapping("/api/v1/patients/{patientId}/contacts")
public class PatientContactController {

    private final PatientContactService service;

    public PatientContactController(PatientContactService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<PatientContactResponse>>> list(
            @PathVariable UUID patientId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(patientId, page, size), "Patient contacts retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<PatientContactResponse>> create(
            @PathVariable UUID patientId,
            @Valid @RequestBody PatientContactRequest request,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(patientId, request, idempotencyKey), "Patient contact created", requestId));
    }
    @PutMapping("/{contactId}")
    public ResponseEntity<ApiResponse<PatientContactResponse>> update(
            @PathVariable UUID patientId,
            @PathVariable UUID contactId,
            @Valid @RequestBody PatientContactRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(patientId, contactId, request), "Patient contact updated", requestId));
    }
    @DeleteMapping("/{contactId}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable UUID patientId,
            @PathVariable UUID contactId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        service.delete(patientId, contactId);
        return ResponseEntity.ok(ApiResponse.success(null, "Patient contact deleted", requestId));
    }
}
