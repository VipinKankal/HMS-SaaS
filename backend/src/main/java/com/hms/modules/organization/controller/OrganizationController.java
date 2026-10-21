package com.hms.modules.organization.controller;


import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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
import com.hms.modules.organization.dto.request.OrganizationRequest;
import com.hms.modules.organization.dto.request.OrganizationStatusRequest;
import com.hms.modules.organization.dto.request.OrganizationPermanentDeleteRequest;
import com.hms.modules.organization.dto.response.OrganizationResponse;
import com.hms.modules.organization.service.OrganizationService;
import com.hms.modules.organization.service.HospitalPermanentDeletionService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Organizations")
@RestController
@RequestMapping("/api/v1/organizations")
public class OrganizationController {

    private final OrganizationService service;
    private final HospitalPermanentDeletionService permanentDeletionService;

    public OrganizationController(OrganizationService service, HospitalPermanentDeletionService permanentDeletionService) {
        this.service = service;
        this.permanentDeletionService = permanentDeletionService;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Organization", description = "list Organization. Service authorization checks include ORGANIZATION_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<OrganizationResponse>>> list(
            @RequestParam(required = false) UUID companyId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(companyId, status, page, size), "Organizations retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Organization", description = "get Organization. Service authorization checks include ORGANIZATION_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<OrganizationResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Organization retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Organization", description = "create Organization. Service authorization checks include ORGANIZATION_CREATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<OrganizationResponse>> create(
            @Valid @RequestBody OrganizationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Organization created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "update Organization", description = "update Organization. Service authorization checks include ORGANIZATION_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<OrganizationResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody OrganizationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Organization updated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "change Status Organization", description = "change Status Organization. Service authorization checks include ORGANIZATION_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<OrganizationResponse>> changeStatus(
            @PathVariable UUID id,
            @Valid @RequestBody OrganizationStatusRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.changeStatus(id, request), "Organization status updated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "delete Organization", description = "delete Organization. Service authorization checks include ORGANIZATION_DELETE, SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable UUID id,
            @Valid @RequestBody OrganizationPermanentDeleteRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        permanentDeletionService.delete(id, request.organizationName());
        return ResponseEntity.ok(ApiResponse.success(null, "Organization deleted", requestId));
    }
}
