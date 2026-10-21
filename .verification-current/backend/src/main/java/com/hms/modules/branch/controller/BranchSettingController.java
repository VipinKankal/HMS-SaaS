package com.hms.modules.branch.controller;


import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.modules.branch.dto.request.BranchSettingRequest;
import com.hms.modules.branch.dto.response.BranchSettingResponse;
import com.hms.modules.branch.service.BranchSettingService;
import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Branches")
@RestController
@RequestMapping("/api/v1/branches/{branchId}/settings")
public class BranchSettingController {

    private final BranchSettingService service;

    public BranchSettingController(BranchSettingService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Branch Setting", description = "get Branch Setting. Service authorization checks include BRANCH_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<BranchSettingResponse>> get(
            @PathVariable UUID branchId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(branchId), "Branch settings retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "update Branch Setting", description = "update Branch Setting. Service authorization checks include BRANCH_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PutMapping
    public ResponseEntity<ApiResponse<BranchSettingResponse>> update(
            @PathVariable UUID branchId,
            @Valid @RequestBody BranchSettingRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(branchId, request), "Branch settings updated", requestId));
    }
}
