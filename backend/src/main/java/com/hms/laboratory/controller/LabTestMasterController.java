package com.hms.laboratory.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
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
import com.hms.laboratory.dto.request.LabTestMasterRequest;
import com.hms.laboratory.dto.request.LabTestMasterStatusUpdateRequest;
import com.hms.laboratory.dto.response.LabTestMasterResponse;
import com.hms.laboratory.service.LabTestMasterService;
@RestController
@RequestMapping({"/api/v1/lab-test-masters", "/api/v1/lab/tests"})
public class LabTestMasterController {

    private final LabTestMasterService service;

    public LabTestMasterController(LabTestMasterService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<LabTestMasterResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Lab test masters retrieved", requestId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<LabTestMasterResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Lab test master retrieved", requestId));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<LabTestMasterResponse>> create(
            @Valid @RequestBody LabTestMasterRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Lab test master created", requestId));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<LabTestMasterResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody LabTestMasterRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Lab test master updated", requestId));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<LabTestMasterResponse>> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody LabTestMasterStatusUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.setStatus(id, request.status()), "Lab test master status updated", requestId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<LabTestMasterResponse>> delete(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.delete(id), "Lab test master deactivated", requestId));
    }
}