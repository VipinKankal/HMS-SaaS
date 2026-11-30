package com.hms.modules.laboratory.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.laboratory.dto.request.SampleTypeRequest;
import com.hms.modules.laboratory.dto.response.SampleTypeResponse;
import com.hms.modules.laboratory.service.SampleTypeService;
@RestController
@RequestMapping("/api/v1/sample-types")
public class SampleTypeController {

    private final SampleTypeService service;

    public SampleTypeController(SampleTypeService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<SampleTypeResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Sample types retrieved", requestId));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SampleTypeResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Sample type retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<SampleTypeResponse>> create(
            @Valid @RequestBody SampleTypeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Sample type created", requestId));
    }
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<SampleTypeResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody SampleTypeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Sample type updated", requestId));
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<SampleTypeResponse>> delete(
            @PathVariable UUID id,
            @Valid @RequestBody SampleTypeStatusRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.delete(id, request.reason()), "Sample type archived", requestId));
    }
    @DeleteMapping("/{id}/permanent")
    public ResponseEntity<Void> hardDelete(@PathVariable UUID id) {
        service.hardDelete(id);
        return ResponseEntity.noContent().build();
    }
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<SampleTypeResponse>> changeStatus(
            @PathVariable UUID id,
            @Valid @RequestBody SampleTypeStatusRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.changeStatus(id, request.status(), request.reason()), "Sample type status updated", requestId));
    }
    public record SampleTypeStatusRequest(
            @jakarta.validation.constraints.NotBlank
            @jakarta.validation.constraints.Pattern(regexp = "(?i)ACTIVE|INACTIVE|ARCHIVED") String status,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 500) String reason) { }
}
