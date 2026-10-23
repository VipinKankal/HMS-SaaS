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
import com.hms.modules.radiology.dto.response.RadiologyOrderResponse;
import com.hms.modules.radiology.dto.response.RadiologyStudyResponse;
import com.hms.modules.radiology.dto.request.RadiologyScheduleRequest;
import com.hms.modules.radiology.service.RadiologyOrderService;
import com.hms.modules.radiology.service.RadiologyStudyService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Radiology")
@RestController
@RequestMapping("/api/v1/radiology/orders")
public class RadiologyOrderController {

    private final RadiologyOrderService service;
    private final RadiologyStudyService studyService;

    public RadiologyOrderController(RadiologyOrderService service, RadiologyStudyService studyService) {
        this.service = service;
        this.studyService = studyService;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Radiology Order", description = "list Radiology Order. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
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
    @io.swagger.v3.oas.annotations.Operation(summary = "get Radiology Order", description = "get Radiology Order. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RadiologyOrderResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Radiology order retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Radiology Order", description = "create Radiology Order. Service authorization checks include RADIOLOGY_ORDER_CREATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<RadiologyOrderResponse>> create(
            @Valid @RequestBody RadiologyOrderRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Radiology order created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "schedule Radiology Order", description = "schedule Radiology Order. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{orderId}/schedule")
    public ResponseEntity<ApiResponse<RadiologyStudyResponse>> schedule(
            @PathVariable UUID orderId,
            @Valid @RequestBody RadiologyScheduleRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                studyService.schedule(orderId, request), "Radiology study scheduled", requestId));
    }
}