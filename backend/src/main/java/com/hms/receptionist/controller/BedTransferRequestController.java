package com.hms.receptionist.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.receptionist.dto.request.BedTransferRequestCreate;
import com.hms.receptionist.dto.response.BedTransferResponse;
import com.hms.receptionist.service.BedTransferRequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Tag(name = "08 Receptionist - Bed Transfers")
@RestController
@RequestMapping("/api/v1/bed-transfer-requests")
public class BedTransferRequestController {

    private final BedTransferRequestService service;

    public BedTransferRequestController(BedTransferRequestService service) {
        this.service = service;
    }

    @Operation(summary = "List bed transfer requests")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<BedTransferResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Transfer requests retrieved", requestId));
    }

    @Operation(summary = "Get bed transfer request")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BedTransferResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Transfer request retrieved", requestId));
    }

    @Operation(summary = "Create bed transfer request", description = "Creates a pending transfer request. Does NOT directly modify bed occupancy.")
    @PostMapping
    public ResponseEntity<ApiResponse<BedTransferResponse>> create(
            @Valid @RequestBody BedTransferRequestCreate request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Transfer request created", requestId));
    }

    @Operation(summary = "Approve bed transfer", description = "Approves and executes the bed transfer. Requires IPD_BED_TRANSFER permission.")
    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<BedTransferResponse>> approve(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.approve(id), "Transfer approved", requestId));
    }

    @Operation(summary = "Reject bed transfer")
    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<BedTransferResponse>> reject(
            @PathVariable UUID id,
            @RequestBody(required = false) String reason,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.reject(id, reason), "Transfer rejected", requestId));
    }
}
