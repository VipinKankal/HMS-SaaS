package com.hms.modules.auth.controller;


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

import com.hms.modules.auth.dto.response.AuthBranchSummary;
import com.hms.modules.auth.dto.response.BranchSelectionResponse;
import com.hms.modules.auth.dto.response.MeResponse;
import com.hms.modules.auth.service.MeService;
import com.hms.common.response.ApiResponse;
import com.hms.security.AuthenticatedUser;
import com.hms.security.AuthorizationService;
import com.hms.common.web.RequestIdFilter;
@RestController
@RequestMapping("/api/v1/me")
public class MeController {

    private final MeService meService;
    private final AuthorizationService authorizationService;

    public MeController(MeService meService, AuthorizationService authorizationService) {
        this.meService = meService;
        this.authorizationService = authorizationService;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<MeResponse>> me(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                meService.me(authorizationService.currentUserId()), "Current user retrieved", requestId));
    }
    @GetMapping("/permissions")
    public ResponseEntity<ApiResponse<Set<String>>> permissions(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                meService.permissions(authorizationService.currentUserId()), "Permissions retrieved", requestId));
    }
    @GetMapping("/features")
    public ResponseEntity<ApiResponse<Set<String>>> features(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                meService.features(authorizationService.currentUserId()), "Features retrieved", requestId));
    }
    @GetMapping("/branches")
    public ResponseEntity<ApiResponse<List<AuthBranchSummary>>> branches(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                meService.branches(authorizationService.currentUserId()), "Branches retrieved", requestId));
    }
    @PostMapping("/branches/{branchId}/select")
    public ResponseEntity<ApiResponse<BranchSelectionResponse>> selectBranch(
            @PathVariable UUID branchId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        AuthenticatedUser identity = authorizationService.currentUser();
        return ResponseEntity.ok(ApiResponse.success(
                meService.selectBranch(identity, branchId),
                "Branch selected", requestId));
    }
}
