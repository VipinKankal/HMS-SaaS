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
@io.swagger.v3.oas.annotations.tags.Tag(name = "receptionist")
@RestController
@RequestMapping("/api/v1/bed-transfer-requests")
public class BedTransferRequestController {

    private final BedTransferRequestService service;

    public BedTransferRequestController(BedTransferRequestService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Bed Transfer Request", description = "list Bed Transfer Request. Service authorization checks include RECEP_BED_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<BedTransferResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Transfer requests retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Bed Transfer Request", description = "get Bed Transfer Request. Service authorization checks include RECEP_BED_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BedTransferResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Transfer request retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Bed Transfer Request", description = "create Bed Transfer Request. Service authorization checks include RECEP_BED_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<BedTransferResponse>> create(
            @Valid @RequestBody BedTransferRequestCreate request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Transfer request created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "approve Bed Transfer Request", description = "approve Bed Transfer Request. Service authorization checks include IPD_BED_TRANSFER. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<BedTransferResponse>> approve(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.approve(id), "Transfer approved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "reject Bed Transfer Request", description = "reject Bed Transfer Request. Service authorization checks include IPD_BED_TRANSFER. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<BedTransferResponse>> reject(
            @PathVariable UUID id,
            @RequestBody(required = false) String reason,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.reject(id, reason), "Transfer rejected", requestId));
    }
}
