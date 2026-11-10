package com.hms.modules.receptionist.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.receptionist.dto.request.AdmissionRequestCreateRequest;
import com.hms.modules.receptionist.dto.request.AdmissionRequestUpdateRequest;
import com.hms.modules.receptionist.dto.response.AdmissionRequestResponse;
import com.hms.modules.receptionist.service.AdmissionRequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;
@RestController
@RequestMapping("/api/v1/admission-requests")
public class AdmissionRequestController {

    private final AdmissionRequestService service;

    public AdmissionRequestController(AdmissionRequestService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AdmissionRequestResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Admission requests retrieved", requestId));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AdmissionRequestResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Admission request retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<AdmissionRequestResponse>> create(
            @Valid @RequestBody AdmissionRequestCreateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Admission request created", requestId));
    }
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AdmissionRequestResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody AdmissionRequestUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Admission request updated", requestId));
    }
    @PostMapping("/{id}/submit")
    public ResponseEntity<ApiResponse<AdmissionRequestResponse>> submit(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.submitForApproval(id), "Admission request submitted", requestId));
    }
    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<AdmissionRequestResponse>> approve(@PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.approve(id), "Admission request approved", requestId));
    }
    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<AdmissionRequestResponse>> reject(@PathVariable UUID id,
            @RequestBody(required = false) String reason,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.reject(id, reason), "Admission request rejected", requestId));
    }
    @PostMapping("/{id}/finalize")
    public ResponseEntity<ApiResponse<AdmissionRequestResponse>> finalizeAdmission(@PathVariable UUID id,
            @RequestHeader(name = "Idempotency-Key") String idempotencyKey,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.finalizeAdmissionIdempotent(id, idempotencyKey), "Admission finalized", requestId));
    }
    @GetMapping("/{id}/admission-slip")
    public ResponseEntity<ApiResponse<com.hms.modules.receptionist.dto.response.AdmissionSlipResponse>> admissionSlip(@PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.admissionSlip(id), "Admission slip retrieved", requestId));
    }
    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<AdmissionRequestResponse>> cancel(
            @PathVariable UUID id,
            @RequestBody(required = false) String reason,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.cancel(id, reason), "Admission request cancelled", requestId));
    }
}
