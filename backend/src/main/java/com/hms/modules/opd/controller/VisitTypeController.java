package com.hms.modules.opd.controller;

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
import com.hms.modules.opd.dto.request.VisitTypeRequest;
import com.hms.modules.opd.dto.response.VisitTypeResponse;
import com.hms.modules.opd.service.VisitTypeService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Outpatient Care")
@RestController
@RequestMapping("/api/v1/visit-types")
public class VisitTypeController {

    private final VisitTypeService service;

    public VisitTypeController(VisitTypeService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Visit Type", description = "list Visit Type. Service authorization checks include OPD_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<VisitTypeResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Visit types retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Visit Type", description = "get Visit Type. Service authorization checks include OPD_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<VisitTypeResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Visit type retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Visit Type", description = "create Visit Type. Service authorization checks include VISIT_TYPE_MANAGE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<VisitTypeResponse>> create(
            @Valid @RequestBody VisitTypeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Visit type created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "update Visit Type", description = "update Visit Type. Service authorization checks include VISIT_TYPE_MANAGE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<VisitTypeResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody VisitTypeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Visit type updated", requestId));
    }
}