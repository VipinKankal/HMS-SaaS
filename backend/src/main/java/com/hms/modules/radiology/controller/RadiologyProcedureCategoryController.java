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
import org.springframework.web.bind.annotation.PatchMapping;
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
@RestController
@RequestMapping("/api/v1/radiology/procedure-categories")
public class RadiologyProcedureCategoryController {

    private final RadiologyProcedureCategoryService service;

    public RadiologyProcedureCategoryController(RadiologyProcedureCategoryService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<RadiologyProcedureCategoryResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Radiology procedure categories retrieved", requestId));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RadiologyProcedureCategoryResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Radiology procedure category retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<RadiologyProcedureCategoryResponse>> create(
            @Valid @RequestBody RadiologyProcedureCategoryRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Radiology procedure category created", requestId));
    }
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<RadiologyProcedureCategoryResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody RadiologyProcedureCategoryRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Radiology procedure category updated", requestId));
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<RadiologyProcedureCategoryResponse>> delete(
            @PathVariable UUID id,
            @Valid @RequestBody StatusRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.delete(id, request.reason()), "Radiology procedure category archived", requestId));
    }
    @DeleteMapping("/{id}/permanent")
    public ResponseEntity<Void> hardDelete(@PathVariable UUID id) {
        service.hardDelete(id);
        return ResponseEntity.noContent().build();
    }
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<RadiologyProcedureCategoryResponse>> changeStatus(
            @PathVariable UUID id, @Valid @RequestBody StatusRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.changeStatus(id, request.status(), request.reason()),
                "Radiology category status updated", requestId));
    }
    public record StatusRequest(
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Pattern(regexp = "(?i)ACTIVE|INACTIVE|ARCHIVED") String status,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 500) String reason) { }
}
