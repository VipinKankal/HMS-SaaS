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

@Tag(name = "07 Receptionist - Admission Requests")
@RestController
@RequestMapping("/api/v1/admission-requests")
public class AdmissionRequestController {

    private final AdmissionRequestService service;

    public AdmissionRequestController(AdmissionRequestService service) {
        this.service = service;
    }

    @Operation(summary = "List admission requests", description = "Paginated list of admission requests for the authenticated branch")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AdmissionRequestResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Admission requests retrieved", requestId));
    }

    @Operation(summary = "Get admission request", description = "Get a single admission request by ID")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AdmissionRequestResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Admission request retrieved", requestId));
    }

    @Operation(summary = "Create admission request", description = "Step 1-5: Create a new admission request (draft)")
    @PostMapping
    public ResponseEntity<ApiResponse<AdmissionRequestResponse>> create(
            @Valid @RequestBody AdmissionRequestCreateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Admission request created", requestId));
    }

    @Operation(summary = "Update admission request", description = "Update a draft admission request")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AdmissionRequestResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody AdmissionRequestUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Admission request updated", requestId));
    }

    @Operation(summary = "Submit admission request for approval", description = "Transition from DRAFT to PENDING_APPROVAL")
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
    public ResponseEntity<ApiResponse<com.hms.receptionist.dto.response.AdmissionSlipResponse>> admissionSlip(@PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.admissionSlip(id), "Admission slip retrieved", requestId));
    }

    @Operation(summary = "Cancel admission request", description = "Cancel a pending or draft admission request")
    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<AdmissionRequestResponse>> cancel(
            @PathVariable UUID id,
            @RequestBody(required = false) String reason,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.cancel(id, reason), "Admission request cancelled", requestId));
    }
}
