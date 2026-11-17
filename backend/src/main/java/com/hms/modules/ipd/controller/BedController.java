package com.hms.modules.ipd.controller;


import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RestController
@RequestMapping("/api/v1/beds")
public class BedController {

    private final BedService service;

    public BedController(BedService service) {
        this.service = service;
    }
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
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BedResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Bed retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<BedResponse>> create(
            @Valid @RequestBody BedRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Bed created", requestId));
    }
    @PostMapping("/bulk")
    public ResponseEntity<ApiResponse<java.util.List<BedResponse>>> createBulk(
            @Valid @RequestBody BulkBedRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.createBulk(request), "Beds created", requestId));
    }
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<BedResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody BedRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Bed updated", requestId));
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<BedResponse>> delete(@PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.delete(id), "Bed deleted", requestId));
    }
    @GetMapping("/options")
    public ResponseEntity<ApiResponse<com.hms.modules.ipd.service.BedInventoryOptions.Options>> options(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.options(), "Bed inventory options retrieved", requestId));
    }
    @PostMapping("/{id}/cleaning-complete")
    public ResponseEntity<ApiResponse<BedResponse>> completeCleaning(@PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.completeCleaning(id), "Bed cleaning completed", requestId));
    }
}
