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
@RestController
@RequestMapping("/api/v1/visit-types")
public class VisitTypeController {

    private final VisitTypeService service;

    public VisitTypeController(VisitTypeService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<VisitTypeResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Visit types retrieved", requestId));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<VisitTypeResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Visit type retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<VisitTypeResponse>> create(
            @Valid @RequestBody VisitTypeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Visit type created", requestId));
    }
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<VisitTypeResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody VisitTypeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Visit type updated", requestId));
    }
}
