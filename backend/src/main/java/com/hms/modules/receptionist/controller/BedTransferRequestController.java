package com.hms.modules.receptionist.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.receptionist.dto.request.BedTransferRequestCreate;
import com.hms.modules.receptionist.dto.response.BedTransferResponse;
import com.hms.modules.receptionist.service.BedTransferRequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;
@RestController
@RequestMapping("/api/v1/bed-transfer-requests")
public class BedTransferRequestController {

    private final BedTransferRequestService service;

    public BedTransferRequestController(BedTransferRequestService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<BedTransferResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Transfer requests retrieved", requestId));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BedTransferResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Transfer request retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<BedTransferResponse>> create(
            @Valid @RequestBody BedTransferRequestCreate request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Transfer request created", requestId));
    }
    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<BedTransferResponse>> approve(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.approve(id), "Transfer approved", requestId));
    }
    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<BedTransferResponse>> reject(
            @PathVariable UUID id,
            @RequestBody(required = false) String reason,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.reject(id, reason), "Transfer rejected", requestId));
    }
}
