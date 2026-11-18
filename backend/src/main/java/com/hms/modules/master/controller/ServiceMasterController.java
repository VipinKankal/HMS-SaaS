package com.hms.modules.master.controller;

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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.master.dto.request.ServiceMasterRequest;
import com.hms.modules.master.dto.response.ServiceMasterResponse;
import com.hms.modules.master.service.ServiceMasterService;
import com.hms.modules.master.dto.request.ServiceCustomValueRequest;
import com.hms.modules.master.dto.response.ServiceCustomValueResponse;
import java.util.List;
@RestController
@RequestMapping("/api/v1/service-masters")
public class ServiceMasterController {

    private final ServiceMasterService service;

    public ServiceMasterController(ServiceMasterService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<ServiceMasterResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, departmentId, page, size), "Service masters retrieved", requestId));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ServiceMasterResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Service master retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<ServiceMasterResponse>> create(
            @Valid @RequestBody ServiceMasterRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Service master created", requestId));
    }
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<ServiceMasterResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody ServiceMasterRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Service master updated", requestId));
    }

    @GetMapping("/{id}/custom-values")
    public ResponseEntity<ApiResponse<List<ServiceCustomValueResponse>>> customValues(@PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.customValues(id), "Custom values retrieved", requestId));
    }

    @PostMapping("/{id}/custom-values")
    public ResponseEntity<ApiResponse<ServiceCustomValueResponse>> saveCustomValue(@PathVariable UUID id,
            @Valid @RequestBody ServiceCustomValueRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.saveCustomValue(id, request), "Custom value saved", requestId));
    }
}
