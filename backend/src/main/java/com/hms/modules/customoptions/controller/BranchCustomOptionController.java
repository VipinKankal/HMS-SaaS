package com.hms.modules.customoptions.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.customoptions.dto.BranchCustomOptionRequest;
import com.hms.modules.customoptions.dto.BranchCustomOptionResponse;
import com.hms.modules.customoptions.service.BranchCustomOptionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/branch/custom-options")
public class BranchCustomOptionController {
    private final BranchCustomOptionService service;

    public BranchCustomOptionController(BranchCustomOptionService service) { this.service = service; }

    @GetMapping
    public ResponseEntity<ApiResponse<List<BranchCustomOptionResponse>>> list(
            @RequestParam(required = false) String fieldKey,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.list(fieldKey), "Custom options retrieved", requestId));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<BranchCustomOptionResponse>> create(
            @Valid @RequestBody BranchCustomOptionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.create(request), "Custom option created", requestId));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<BranchCustomOptionResponse>> status(
            @PathVariable UUID id, @RequestParam String value,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.updateStatus(id, value), "Custom option status updated", requestId));
    }
}
