package com.hms.modules.radiology.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;
import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.radiology.dto.request.RadiologyProcedureBulkUpdateRequest;
import com.hms.modules.radiology.dto.request.RadiologyProcedureRequest;
import com.hms.modules.radiology.dto.response.RadiologyProcedureResponse;
import com.hms.modules.radiology.service.RadiologyProcedureService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Radiology")
@RestController
@RequestMapping("/api/v1/radiology/procedures")
public class RadiologyProcedureController {

    private final RadiologyProcedureService service;

    public RadiologyProcedureController(RadiologyProcedureService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Radiology Procedure", description = "list Radiology Procedure. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<RadiologyProcedureResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Radiology procedures retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Radiology Procedure", description = "get Radiology Procedure. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RadiologyProcedureResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Radiology procedure retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Radiology Procedure", description = "create Radiology Procedure. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<RadiologyProcedureResponse>> create(
            @Valid @RequestBody RadiologyProcedureRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Radiology procedure created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "update Radiology Procedure", description = "update Radiology Procedure. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<RadiologyProcedureResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody RadiologyProcedureRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Radiology procedure updated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "delete Radiology Procedure", description = "delete Radiology Procedure. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<RadiologyProcedureResponse>> delete(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.delete(id), "Radiology procedure deactivated", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "set Status Radiology Procedure", description = "set Status Radiology Procedure. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<RadiologyProcedureResponse>> setStatus(
            @PathVariable UUID id,
            @RequestParam String status,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.setStatus(id, status), "Radiology procedure status updated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Bulk Radiology Procedure", description = "create Bulk Radiology Procedure. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/bulk")
    public ResponseEntity<ApiResponse<List<RadiologyProcedureResponse>>> createBulk(
            @Valid @RequestBody BulkRadiologyProcedureRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.createBulk(request.items()), "Radiology services created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "pricing status Radiology Procedure", description = "pricing status Radiology Procedure. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}/pricing-status")
    public ResponseEntity<ApiResponse<Map<String, Object>>> pricingStatus(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.pricingStatus(id), "Radiology procedure pricing status retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "bulk update Radiology Procedure", description = "bulk update Radiology Procedure. Allowed metadata fields only; price/discount/tax rejected. Requires HOSPITAL_ADMIN.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PatchMapping("/bulk")
    public ResponseEntity<ApiResponse<List<RadiologyProcedureResponse>>> updateBulk(
            @Valid @RequestBody BulkRadiologyProcedureUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.updateBulk(request.items()), "Radiology services bulk updated", requestId));
    }
    public record BulkRadiologyProcedureRequest(@NotEmpty(message = "at least one service is required")
                                                @Valid List<@Valid RadiologyProcedureRequest> items) { }
    public record BulkRadiologyProcedureUpdateRequest(@NotEmpty(message = "at least one service is required")
                                                      @Valid List<@Valid RadiologyProcedureBulkUpdateRequest> items) { }
}
