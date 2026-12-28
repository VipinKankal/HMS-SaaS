package com.hms.modules.patient.controller;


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
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.patient.dto.request.PatientIdentifierRequest;
import com.hms.modules.patient.dto.response.PatientIdentifierResponse;
import com.hms.modules.patient.service.PatientIdentifierService;
@RestController
@RequestMapping("/api/v1/patients/{patientId}/identifiers")
public class PatientIdentifierController {

    private final PatientIdentifierService service;

    public PatientIdentifierController(PatientIdentifierService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<PatientIdentifierResponse>>> list(
            @PathVariable UUID patientId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "false") boolean reveal,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(patientId, page, size, reveal), "Patient identifiers retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<PatientIdentifierResponse>> create(
            @PathVariable UUID patientId,
            @Valid @RequestBody PatientIdentifierRequest request,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(patientId, request, idempotencyKey), "Patient identifier created", requestId));
    }
    @DeleteMapping("/{identifierId}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable UUID patientId,
            @PathVariable UUID identifierId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        service.delete(patientId, identifierId);
        return ResponseEntity.ok(ApiResponse.success(null, "Patient identifier deleted", requestId));
    }
}
