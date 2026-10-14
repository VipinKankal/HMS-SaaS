package com.hms.radiology.controller;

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
import com.hms.radiology.dto.request.RadiologyProcedureRequest;
import com.hms.radiology.dto.response.RadiologyProcedureResponse;
import com.hms.radiology.service.RadiologyProcedureService;
@RestController
@RequestMapping("/api/v1/radiology/procedures")
public class RadiologyProcedureController {

    private final RadiologyProcedureService service;

    public RadiologyProcedureController(RadiologyProcedureService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<RadiologyProcedureResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Radiology procedures retrieved", requestId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RadiologyProcedureResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Radiology procedure retrieved", requestId));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RadiologyProcedureResponse>> create(
            @Valid @RequestBody RadiologyProcedureRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Radiology procedure created", requestId));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<RadiologyProcedureResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody RadiologyProcedureRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Radiology procedure updated", requestId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<RadiologyProcedureResponse>> delete(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.delete(id), "Radiology procedure deactivated", requestId));
    }
}