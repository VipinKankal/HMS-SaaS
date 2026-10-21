package com.hms.security.rbac.controller;


import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.common.web.RequestIdFilter;
import com.hms.security.rbac.PermissionResponse;
import com.hms.security.rbac.service.PermissionService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Roles & Permissions")
@RestController
@RequestMapping("/api/v1/permissions")
public class PermissionController {

    private final PermissionService permissionService;
    private final AuthorizationService authorizationService;

    public PermissionController(PermissionService permissionService, AuthorizationService authorizationService) {
        this.permissionService = permissionService;
        this.authorizationService = authorizationService;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Permission", description = "list Permission. Service authorization checks include ROLE_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<PermissionResponse>>> list(
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorizationService.requirePermission("ROLE_VIEW");
        return ResponseEntity.ok(ApiResponse.success(
                permissionService.list(module, action, status, page, size), "Permissions retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Permission", description = "get Permission. Service authorization checks include ROLE_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{permissionId}")
    public ResponseEntity<ApiResponse<PermissionResponse>> get(
            @PathVariable UUID permissionId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorizationService.requirePermission("ROLE_VIEW");
        return ResponseEntity.ok(ApiResponse.success(
                permissionService.get(permissionId), "Permission retrieved", requestId));
    }
}
