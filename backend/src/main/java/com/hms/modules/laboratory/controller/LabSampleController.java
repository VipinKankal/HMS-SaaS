package com.hms.modules.laboratory.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.laboratory.dto.request.LabSampleRejectRequest;
import com.hms.modules.laboratory.dto.request.LabSampleRequest;
import com.hms.modules.laboratory.dto.response.LabSampleResponse;
import com.hms.modules.laboratory.service.LabSampleService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Laboratory")
@RestController
@RequestMapping({"/api/v1/lab-samples", "/api/v1/lab"})
public class LabSampleController {

    private final LabSampleService service;

    public LabSampleController(LabSampleService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Lab Sample", description = "list Lab Sample. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/samples")
    public ResponseEntity<ApiResponse<PageResponse<LabSampleResponse>>> list(
            @RequestParam(required = false) UUID labOrderId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(labOrderId, status, page, size), "Lab samples retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list By Order Lab Sample", description = "list By Order Lab Sample. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/order/{labOrderId}")
    public ResponseEntity<ApiResponse<List<LabSampleResponse>>> listByOrder(
            @PathVariable UUID labOrderId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByOrder(labOrderId), "Lab samples retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "collect Lab Sample", description = "collect Lab Sample. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping({"/order/{labOrderId}", "/orders/{labOrderId}/samples"})
    public ResponseEntity<ApiResponse<LabSampleResponse>> collect(
            @PathVariable UUID labOrderId,
            @Valid @RequestBody LabSampleRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.collect(labOrderId, request), "Lab sample collected", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "mark Collected Lab Sample", description = "mark Collected Lab Sample. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/samples/{sampleId}/collect")
    public ResponseEntity<ApiResponse<LabSampleResponse>> markCollected(
            @PathVariable UUID sampleId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.markCollected(sampleId), "Lab sample collected", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "receive Lab Sample", description = "receive Lab Sample. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @RequestMapping(path = {"/{id}/receive", "/samples/{id}/receive"},
            method = {RequestMethod.PUT, RequestMethod.POST})
    public ResponseEntity<ApiResponse<LabSampleResponse>> receive(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.receive(id), "Lab sample received", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "reject Lab Sample", description = "reject Lab Sample. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @RequestMapping(path = {"/{id}/reject", "/samples/{id}/reject"},
            method = {RequestMethod.PUT, RequestMethod.POST})
    public ResponseEntity<ApiResponse<LabSampleResponse>> reject(
            @PathVariable UUID id,
            @Valid @RequestBody LabSampleRejectRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.reject(id, request.reason()), "Lab sample rejected", requestId));
    }
}
