package com.hms.modules.customoptions.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.customoptions.dto.BranchServiceAssignmentRequest;
import com.hms.modules.customoptions.dto.BranchServiceAssignmentResponse;
import com.hms.modules.customoptions.service.BranchServiceAssignmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/branch-assignments")
public class BranchServiceAssignmentController {
    private final BranchServiceAssignmentService service;
    public BranchServiceAssignmentController(BranchServiceAssignmentService service) { this.service = service; }

    @GetMapping
    public ResponseEntity<ApiResponse<List<BranchServiceAssignmentResponse>>> list(
            @RequestParam(required = false) UUID branchId, @RequestParam(required = false) UUID serviceId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.list(branchId, serviceId), "Branch assignments retrieved", requestId));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<List<BranchServiceAssignmentResponse>>> assign(
            @Valid @RequestBody BranchServiceAssignmentRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.assign(request), "Service assigned successfully", requestId));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<BranchServiceAssignmentResponse>> status(
            @PathVariable UUID id, @RequestParam String value,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.status(id, value), "Assignment status updated", requestId));
    }
}
