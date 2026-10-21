package com.hms.modules.laboratory.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.laboratory.dto.request.LabOrderRequest;
import com.hms.modules.laboratory.dto.request.LabOrderStatusUpdateRequest;
import com.hms.modules.laboratory.dto.response.LabOrderResponse;
import com.hms.modules.laboratory.service.LabOrderService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Laboratory")
@RestController
@RequestMapping({"/api/v1/lab-orders", "/api/v1/lab/orders"})
public class LabOrderController {

    private final LabOrderService service;

    public LabOrderController(LabOrderService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Lab Order", description = "list Lab Order. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<LabOrderResponse>>> list(
            @RequestParam(required = false) UUID patientId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(patientId, status, page, size), "Lab orders retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Lab Order", description = "get Lab Order. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<LabOrderResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Lab order retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Lab Order", description = "create Lab Order. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<LabOrderResponse>> create(
            @Valid @RequestBody LabOrderRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Lab order created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "update Status Lab Order", description = "update Status Lab Order. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PutMapping("/{id}/status")
    public ResponseEntity<ApiResponse<LabOrderResponse>> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody LabOrderStatusUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.updateStatus(id, request.status()), "Lab order status updated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "cancel Lab Order", description = "cancel Lab Order. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<LabOrderResponse>> cancel(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.updateStatus(id, "CANCELLED"), "Lab order cancelled", requestId));
    }
}