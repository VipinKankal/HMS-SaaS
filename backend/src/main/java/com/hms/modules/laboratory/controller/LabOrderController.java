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
import com.hms.modules.laboratory.dto.request.LabOrderCancellationRequest;
import com.hms.modules.laboratory.dto.request.LabOrderStatusUpdateRequest;
import com.hms.modules.laboratory.dto.response.LabOrderResponse;
import com.hms.modules.laboratory.service.LabOrderService;
@RestController
@RequestMapping({"/api/v1/lab-orders", "/api/v1/lab/orders"})
public class LabOrderController {

    private final LabOrderService service;
    private final com.hms.common.idempotency.IdempotencyService idempotency;
    private final com.hms.security.AuthorizationService authorization;

    @org.springframework.beans.factory.annotation.Autowired
    public LabOrderController(
            LabOrderService service,
            com.hms.common.idempotency.IdempotencyService idempotency,
            com.hms.security.AuthorizationService authorization) {
        this.service = service;
        this.idempotency = idempotency;
        this.authorization = authorization;
    }

    public LabOrderController(LabOrderService service) {
        this(service, null, null);
    }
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
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<LabOrderResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Lab order retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<LabOrderResponse>> create(
            @Valid @RequestBody LabOrderRequest request,
            @org.springframework.web.bind.annotation.RequestHeader(name = "Idempotency-Key", required = false) String key,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        LabOrderResponse order = key == null || idempotency == null || authorization == null
                ? service.create(request)
                : idempotency.executeWithAuthorization(
                        key, "LAB_ORDER_CREATE", request, LabOrderResponse.class,
                        () -> authorization.requireAnyPermission("LAB_ORDER_CREATE", "PATIENT_BILL_CREATE"),
                        () -> service.create(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                order, "Lab order created", requestId));
    }
    @PutMapping("/{id}/status")
    public ResponseEntity<ApiResponse<LabOrderResponse>> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody LabOrderStatusUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.updateStatus(id, request.status()), "Lab order status updated", requestId));
    }
    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<LabOrderResponse>> cancel(
            @PathVariable UUID id,
            @Valid @RequestBody LabOrderCancellationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.cancel(id, request.reason()), "Lab order cancelled", requestId));
    }
}
