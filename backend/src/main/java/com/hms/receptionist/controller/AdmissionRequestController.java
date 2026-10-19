package com.hms.receptionist.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.receptionist.dto.request.AdmissionRequestCreateRequest;
import com.hms.receptionist.dto.request.AdmissionRequestUpdateRequest;
import com.hms.receptionist.dto.response.AdmissionRequestResponse;
import com.hms.receptionist.service.AdmissionRequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;
@io.swagger.v3.oas.annotations.tags.Tag(name = "receptionist")
@RestController
@RequestMapping("/api/v1/admission-requests")
public class AdmissionRequestController {

    private final AdmissionRequestService service;

    public AdmissionRequestController(AdmissionRequestService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Admission Request", description = "list Admission Request. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AdmissionRequestResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Admission requests retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Admission Request", description = "get Admission Request. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AdmissionRequestResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Admission request retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Admission Request", description = "create Admission Request. Service authorization checks include RECEP_ADMISSION_CREATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<AdmissionRequestResponse>> create(
            @Valid @RequestBody AdmissionRequestCreateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Admission request created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "update Admission Request", description = "update Admission Request. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AdmissionRequestResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody AdmissionRequestUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Admission request updated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "submit Admission Request", description = "submit Admission Request. Service authorization checks include RECEP_ADMISSION_CREATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/submit")
    public ResponseEntity<ApiResponse<AdmissionRequestResponse>> submit(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.submitForApproval(id), "Admission request submitted", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "approve Admission Request", description = "approve Admission Request. Service authorization checks include IPD_ADMISSION_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<AdmissionRequestResponse>> approve(@PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.approve(id), "Admission request approved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "reject Admission Request", description = "reject Admission Request. Service authorization checks include IPD_ADMISSION_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<AdmissionRequestResponse>> reject(@PathVariable UUID id,
            @RequestBody(required = false) String reason,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.reject(id, reason), "Admission request rejected", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "finalize Admission Admission Request", description = "finalize Admission Admission Request. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/finalize")
    public ResponseEntity<ApiResponse<AdmissionRequestResponse>> finalizeAdmission(@PathVariable UUID id,
            @RequestHeader(name = "Idempotency-Key") String idempotencyKey,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.finalizeAdmissionIdempotent(id, idempotencyKey), "Admission finalized", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "admission Slip Admission Request", description = "admission Slip Admission Request. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}/admission-slip")
    public ResponseEntity<ApiResponse<com.hms.receptionist.dto.response.AdmissionSlipResponse>> admissionSlip(@PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.admissionSlip(id), "Admission slip retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "cancel Admission Request", description = "cancel Admission Request. Service authorization checks include RECEP_ADMISSION_CREATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<AdmissionRequestResponse>> cancel(
            @PathVariable UUID id,
            @RequestBody(required = false) String reason,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.cancel(id, reason), "Admission request cancelled", requestId));
    }
}
