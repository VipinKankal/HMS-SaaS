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
import com.hms.modules.radiology.dto.request.RadiologyModalityRequest;
import com.hms.modules.radiology.dto.response.RadiologyModalityResponse;
import com.hms.modules.radiology.service.RadiologyModalityService;
@RestController
@RequestMapping("/api/v1/radiology/modalities")
public class RadiologyModalityController {

    private final RadiologyModalityService service;

    public RadiologyModalityController(RadiologyModalityService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RadiologyModalityResponse>> create(
            @Valid @RequestBody RadiologyModalityRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Radiology modality created", requestId));
    }

    @PostMapping("/ensure-defaults")
    public ResponseEntity<ApiResponse<Void>> ensureDefaults(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        service.ensureDefaultModalities();
        return ResponseEntity.ok(ApiResponse.success(null, "Default radiology modalities are ready", requestId));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<RadiologyModalityResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Radiology modalities retrieved", requestId));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RadiologyModalityResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Radiology modality retrieved", requestId));
    }
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<RadiologyModalityResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody RadiologyModalityRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Radiology modality updated", requestId));
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<RadiologyModalityResponse>> delete(
            @PathVariable UUID id,
            @Valid @RequestBody StatusRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.delete(id, request.reason()), "Radiology modality archived", requestId));
    }
    @DeleteMapping("/{id}/permanent")
    public ResponseEntity<Void> hardDelete(@PathVariable UUID id) {
        service.hardDelete(id);
        return ResponseEntity.noContent().build();
    }
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<RadiologyModalityResponse>> changeStatus(
            @PathVariable UUID id, @Valid @RequestBody StatusRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.changeStatus(id, request.status(), request.reason()),
                "Radiology modality status updated", requestId));
    }
    public record StatusRequest(
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Pattern(regexp = "(?i)ACTIVE|INACTIVE|ARCHIVED") String status,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 500) String reason) { }
}
