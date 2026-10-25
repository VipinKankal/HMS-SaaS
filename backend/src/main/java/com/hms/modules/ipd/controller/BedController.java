package com.hms.modules.ipd.controller;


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
import com.hms.modules.ipd.dto.request.BedRequest;
import com.hms.modules.ipd.dto.request.BulkBedRequest;
import com.hms.modules.ipd.dto.response.BedResponse;
import com.hms.modules.ipd.service.BedService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Inpatient Care")
@RestController
@RequestMapping("/api/v1/beds")
public class BedController {

    private final BedService service;

    public BedController(BedService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Bed", description = "list Bed. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<BedResponse>>> list(
            @RequestParam(required = false) UUID roomId,
            @RequestParam(required = false) UUID wardId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String bedType,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(roomId, wardId, status, bedType, active, search, page, size), "Beds retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "available Bed", description = "available Bed. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/available")
    public ResponseEntity<ApiResponse<PageResponse<BedResponse>>> available(
            @RequestParam(required = false) UUID roomId,
            @RequestParam(required = false) UUID wardId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listAvailable(roomId, wardId, page, size), "Available beds retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Bed", description = "get Bed. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BedResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Bed retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Bed", description = "create Bed. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<BedResponse>> create(
            @Valid @RequestBody BedRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Bed created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Bulk Bed", description = "create Bulk Bed. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/bulk")
    public ResponseEntity<ApiResponse<java.util.List<BedResponse>>> createBulk(
            @Valid @RequestBody BulkBedRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.createBulk(request), "Beds created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "update Bed", description = "update Bed. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<BedResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody BedRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Bed updated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "options Bed", description = "options Bed. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/options")
    public ResponseEntity<ApiResponse<com.hms.modules.ipd.service.BedInventoryOptions.Options>> options(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.options(), "Bed inventory options retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "complete Cleaning Bed", description = "complete Cleaning Bed. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/cleaning-complete")
    public ResponseEntity<ApiResponse<BedResponse>> completeCleaning(@PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.completeCleaning(id), "Bed cleaning completed", requestId));
    }
}
