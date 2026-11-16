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
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.master.dto.request.GenderMasterRequest;
import com.hms.modules.master.dto.response.GenderMasterResponse;
import com.hms.modules.master.service.GenderMasterService;
@RestController
@RequestMapping("/api/v1/gender-masters")
public class GenderMasterController {

    private final GenderMasterService service;

    public GenderMasterController(GenderMasterService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<GenderMasterResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Gender masters retrieved", requestId));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<GenderMasterResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Gender master retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<GenderMasterResponse>> create(
            @Valid @RequestBody GenderMasterRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Gender master created", requestId));
    }
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<GenderMasterResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody GenderMasterRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Gender master updated", requestId));
    }
}
