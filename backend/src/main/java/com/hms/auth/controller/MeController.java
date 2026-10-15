package com.hms.auth.controller;


import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.hms.auth.dto.response.AuthBranchSummary;
import com.hms.auth.dto.response.BranchSelectionResponse;
import com.hms.auth.dto.response.MeResponse;
import com.hms.auth.service.MeService;
import com.hms.common.response.ApiResponse;
import com.hms.common.security.AuthorizationService;
import com.hms.common.web.RequestIdFilter;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Shared - User Profile (Me)")
@RestController
@RequestMapping("/api/v1/me")
public class MeController {

    private final MeService meService;
    private final AuthorizationService authorizationService;

    public MeController(MeService meService, AuthorizationService authorizationService) {
        this.meService = meService;
        this.authorizationService = authorizationService;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "me Me", description = "me Me. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "Shared - User Profile (Me)")
    @GetMapping
    public ResponseEntity<ApiResponse<MeResponse>> me(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                meService.me(authorizationService.currentUserId()), "Current user retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "permissions Me", description = "permissions Me. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "Shared - User Profile (Me)")
    @GetMapping("/permissions")
    public ResponseEntity<ApiResponse<Set<String>>> permissions(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                meService.permissions(authorizationService.currentUserId()), "Permissions retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "features Me", description = "features Me. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "Shared - User Profile (Me)")
    @GetMapping("/features")
    public ResponseEntity<ApiResponse<Set<String>>> features(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                meService.features(authorizationService.currentUserId()), "Features retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "branches Me", description = "branches Me. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "Shared - User Profile (Me)")
    @GetMapping("/branches")
    public ResponseEntity<ApiResponse<List<AuthBranchSummary>>> branches(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                meService.branches(authorizationService.currentUserId()), "Branches retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "select Branch Me", description = "select Branch Me. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "Shared - User Profile (Me)")
    @PostMapping("/branches/{branchId}/select")
    public ResponseEntity<ApiResponse<BranchSelectionResponse>> selectBranch(
            @PathVariable UUID branchId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                meService.selectBranch(authorizationService.currentUserId(), branchId),
                "Branch selected", requestId));
    }
}
