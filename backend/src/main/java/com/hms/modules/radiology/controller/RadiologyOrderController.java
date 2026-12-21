package com.hms.modules.radiology.controller;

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
import com.hms.modules.radiology.dto.request.RadiologyOrderRequest;
import com.hms.modules.radiology.dto.request.RadiologyOrderCancellationRequest;
import com.hms.modules.radiology.dto.response.RadiologyOrderResponse;
import com.hms.modules.radiology.dto.response.RadiologyStudyResponse;
import com.hms.modules.radiology.dto.request.RadiologyScheduleRequest;
import com.hms.modules.radiology.service.RadiologyOrderService;
import com.hms.modules.radiology.service.RadiologyStudyService;
@RestController
@RequestMapping("/api/v1/radiology/orders")
public class RadiologyOrderController {

    private final RadiologyOrderService service;
    private final RadiologyStudyService studyService;
    private final com.hms.common.idempotency.IdempotencyService idempotency;
    private final com.hms.security.AuthorizationService authorization;

    @org.springframework.beans.factory.annotation.Autowired
    public RadiologyOrderController(
            RadiologyOrderService service,
            RadiologyStudyService studyService,
            com.hms.common.idempotency.IdempotencyService idempotency,
            com.hms.security.AuthorizationService authorization) {
        this.service = service;
        this.studyService = studyService;
        this.idempotency = idempotency;
        this.authorization = authorization;
    }

    public RadiologyOrderController(RadiologyOrderService service, RadiologyStudyService studyService) {
        this(service, studyService, null, null);
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<RadiologyOrderResponse>>> list(
            @RequestParam(required = false) UUID patientId,
            @RequestParam(required = false) UUID procedureId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(patientId, procedureId, status, page, size),
                "Radiology orders retrieved", requestId));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RadiologyOrderResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Radiology order retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<RadiologyOrderResponse>> create(
            @Valid @RequestBody RadiologyOrderRequest request,
            @org.springframework.web.bind.annotation.RequestHeader(name = "Idempotency-Key", required = false) String key,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        RadiologyOrderResponse order = key == null || idempotency == null || authorization == null
                ? service.create(request)
                : idempotency.executeWithAuthorization(
                        key, "RADIOLOGY_ORDER_CREATE", request, RadiologyOrderResponse.class,
                        () -> authorization.requireAnyPermission("RADIOLOGY_ORDER_CREATE", "PATIENT_BILL_CREATE"),
                        () -> service.create(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                order, "Radiology order created", requestId));
    }
    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<RadiologyOrderResponse>> cancel(
            @PathVariable UUID id,
            @Valid @RequestBody RadiologyOrderCancellationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.cancel(id, request.reason()), "Radiology order cancelled", requestId));
    }
    @PostMapping("/{orderId}/schedule")
    public ResponseEntity<ApiResponse<RadiologyStudyResponse>> schedule(
            @PathVariable UUID orderId,
            @Valid @RequestBody RadiologyScheduleRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                studyService.schedule(orderId, request), "Radiology study scheduled", requestId));
    }
}
