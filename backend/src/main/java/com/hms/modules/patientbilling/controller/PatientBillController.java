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
@io.swagger.v3.oas.annotations.tags.Tag(name = "Patient Billing")
@RestController
@RequestMapping("/api/v1/patient-bills")
public class PatientBillController {

    private final PatientBillService service;

    public PatientBillController(PatientBillService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Patient Bill", description = "list Patient Bill. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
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
    @io.swagger.v3.oas.annotations.Operation(summary = "get Patient Bill", description = "get Patient Bill. Service authorization checks include PATIENT_BILL_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PatientBillResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Patient bill retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Patient Bill", description = "create Patient Bill. Service authorization checks include PATIENT_BILL_CREATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<PatientBillResponse>> create(
            @Valid @RequestBody PatientBillCreateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Patient bill created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "issue Patient Bill", description = "issue Patient Bill. Service authorization checks include PATIENT_BILL_CREATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{billId}/issue")
    public ResponseEntity<ApiResponse<PatientBillResponse>> issue(
            @PathVariable UUID billId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.issue(billId), "Patient bill issued", requestId));
    }
}