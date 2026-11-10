package com.hms.security.rbac.controller;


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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.security.rbac.dto.request.RolePermissionUpdateRequest;
import com.hms.security.rbac.dto.request.RoleRequest;
import com.hms.security.rbac.dto.response.RolePermissionsResponse;
import com.hms.security.rbac.dto.response.RoleResponse;
import com.hms.security.rbac.service.RoleService;
@RestController
@RequestMapping("/api/v1/roles")
public class RoleController {

    private final RoleService roleService;

    public RoleController(RoleService roleService) {
        this.roleService = roleService;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<RoleResponse>>> list(
            @RequestParam(required = false) UUID organizationId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                roleService.list(organizationId, status, page, size), "Roles retrieved", requestId));
    }
    @GetMapping("/{roleId}")
    public ResponseEntity<ApiResponse<RoleResponse>> get(
            @PathVariable UUID roleId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                roleService.get(roleId), "Role retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<RoleResponse>> create(
            @Valid @RequestBody RoleRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                roleService.create(request), "Role created", requestId));
    }
    @PutMapping("/{roleId}")
    public ResponseEntity<ApiResponse<RoleResponse>> update(
            @PathVariable UUID roleId,
            @Valid @RequestBody RoleRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                roleService.update(roleId, request), "Role updated", requestId));
    }
    @DeleteMapping("/{roleId}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable UUID roleId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        roleService.delete(roleId);
        return ResponseEntity.ok(ApiResponse.success(null, "Role deleted", requestId));
    }
    @GetMapping("/{roleId}/permissions")
    public ResponseEntity<ApiResponse<RolePermissionsResponse>> permissions(
            @PathVariable UUID roleId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                roleService.permissions(roleId), "Role permissions retrieved", requestId));
    }
    @PutMapping("/{roleId}/permissions")
    public ResponseEntity<ApiResponse<RolePermissionsResponse>> replacePermissions(
            @PathVariable UUID roleId,
            @Valid @RequestBody RolePermissionUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                roleService.replacePermissions(roleId, request), "Role permissions updated", requestId));
    }
}
