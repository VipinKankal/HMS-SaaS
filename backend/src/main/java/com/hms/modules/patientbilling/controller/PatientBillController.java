package com.hms.modules.patientbilling.controller;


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
import com.hms.modules.patientbilling.dto.request.PatientBillCreateRequest;
import com.hms.modules.patientbilling.dto.response.PatientBillResponse;
import com.hms.modules.patientbilling.service.PatientBillService;
@RestController
@RequestMapping("/api/v1/patient-bills")
public class PatientBillController {

    private final PatientBillService service;

    public PatientBillController(PatientBillService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<PatientBillResponse>>> list(
            @RequestParam(required = false) UUID patientId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(patientId, status, page, size), "Patient bills retrieved", requestId));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PatientBillResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Patient bill retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<PatientBillResponse>> create(
            @Valid @RequestBody PatientBillCreateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Patient bill created", requestId));
    }
    @PostMapping("/{billId}/issue")
    public ResponseEntity<ApiResponse<PatientBillResponse>> issue(
            @PathVariable UUID billId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.issue(billId), "Patient bill issued", requestId));
    }
}
