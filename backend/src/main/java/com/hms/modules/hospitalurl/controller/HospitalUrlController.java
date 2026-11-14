package com.hms.modules.hospitalurl.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.hospitalurl.dto.HospitalUrlRequest;
import com.hms.modules.hospitalurl.dto.HospitalUrlUpdateRequest;
import com.hms.modules.hospitalurl.dto.HospitalUrlResponse;
import com.hms.modules.hospitalurl.dto.HospitalUrlHistoryResponse;
import com.hms.modules.hospitalurl.service.HospitalUrlService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/super-admin/hospitals/{hospitalId}/url")
public class HospitalUrlController {

    private final HospitalUrlService service;

    public HospitalUrlController(HospitalUrlService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<HospitalUrlResponse>> getUrl(
            @PathVariable UUID hospitalId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        var url = service.getUrlByOrganization(hospitalId);
        return ResponseEntity.ok(ApiResponse.success(toResponse(url), "Hospital URL retrieved", requestId));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<HospitalUrlResponse>> reserveUrl(
            @PathVariable UUID hospitalId,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody HospitalUrlRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        var url = service.reserveUrl(hospitalId, request.urlSlug(), request.fullUrl());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(toResponse(url), "Hospital URL reserved", requestId));
    }

    @PatchMapping
    public ResponseEntity<ApiResponse<HospitalUrlResponse>> updateUrl(
            @PathVariable UUID hospitalId,
            @Valid @RequestBody HospitalUrlUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        var url = service.updateUrl(hospitalId, request);
        return ResponseEntity.ok(ApiResponse.success(toResponse(url), "Hospital URL updated", requestId));
    }

    @PostMapping("/lock")
    public ResponseEntity<ApiResponse<HospitalUrlResponse>> lockUrl(
            @PathVariable UUID hospitalId,
            @RequestHeader("Idempotency-Key") String key,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        var url = service.lockUrl(hospitalId);
        return ResponseEntity.ok(ApiResponse.success(toResponse(url), "Hospital URL locked", requestId));
    }

    @PostMapping("/unlock")
    public ResponseEntity<ApiResponse<HospitalUrlResponse>> unlockUrl(
            @PathVariable UUID hospitalId,
            @RequestHeader("Idempotency-Key") String key,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        var url = service.unlockUrl(hospitalId);
        return ResponseEntity.ok(ApiResponse.success(toResponse(url), "Hospital URL unlocked", requestId));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<List<HospitalUrlHistoryResponse>>> getHistory(
            @PathVariable UUID hospitalId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        var url = service.getUrlByOrganization(hospitalId);
        var history = service.getUrlHistory(url.getId()).stream()
                .map(h -> new HospitalUrlHistoryResponse(h.getId(), h.getAction(), h.getOldStatus(),
                        h.getNewStatus(), h.getActorId(), h.getActorRole(), h.getCreatedAt()))
                .collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success(history, "URL history retrieved", requestId));
    }

    private HospitalUrlResponse toResponse(com.hms.modules.hospitalurl.entity.HospitalUrl url) {
        return new HospitalUrlResponse(url.getId(), url.getOrganizationId(), url.getUrlSlug(),
                url.getFullUrl(), url.getStatus(), url.getReservedAt(), url.getActivatedAt(),
                url.getLockedAt(), url.getUnlockedAt(), url.getLockedBy());
    }
}
