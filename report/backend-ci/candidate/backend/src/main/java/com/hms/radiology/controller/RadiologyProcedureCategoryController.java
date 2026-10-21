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
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.radiology.dto.request.RadiologyProcedureCategoryRequest;
import com.hms.modules.radiology.dto.response.RadiologyProcedureCategoryResponse;
import com.hms.modules.radiology.service.RadiologyProcedureCategoryService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Radiology")
@RestController
@RequestMapping("/api/v1/radiology/procedure-categories")
public class RadiologyProcedureCategoryController {

    private final RadiologyProcedureCategoryService service;

    public RadiologyProcedureCategoryController(RadiologyProcedureCategoryService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Radiology Procedure Category", description = "list Radiology Procedure Category. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<RadiologyProcedureCategoryResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Radiology procedure categories retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Radiology Procedure Category", description = "get Radiology Procedure Category. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RadiologyProcedureCategoryResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Radiology procedure category retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Radiology Procedure Category", description = "create Radiology Procedure Category. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<RadiologyProcedureCategoryResponse>> create(
            @Valid @RequestBody RadiologyProcedureCategoryRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Radiology procedure category created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "update Radiology Procedure Category", description = "update Radiology Procedure Category. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<RadiologyProcedureCategoryResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody RadiologyProcedureCategoryRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Radiology procedure category updated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "delete Radiology Procedure Category", description = "delete Radiology Procedure Category. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<RadiologyProcedureCategoryResponse>> delete(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.delete(id), "Radiology procedure category deactivated", requestId));
    }
}