package com.hms.security.rbac.controller;


import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.security.rbac.dto.request.UserRoleAssignmentRequest;
import com.hms.security.rbac.dto.response.UserRoleResponse;
import com.hms.security.rbac.service.UserRoleService;
@RestController
@RequestMapping("/api/v1/users/{userId}/roles")
public class UserRoleController {

    private final UserRoleService userRoleService;

    public UserRoleController(UserRoleService userRoleService) {
        this.userRoleService = userRoleService;
    }
    @PostMapping
    public ResponseEntity<ApiResponse<UserRoleResponse>> assign(
            @PathVariable UUID userId,
            @Valid @RequestBody UserRoleAssignmentRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                userRoleService.assign(userId, request), "Role assigned", requestId));
    }
    @DeleteMapping("/{roleId}")
    public ResponseEntity<ApiResponse<Void>> remove(
            @PathVariable UUID userId,
            @PathVariable UUID roleId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        userRoleService.remove(userId, roleId);
        return ResponseEntity.ok(ApiResponse.success(null, "Role removed", requestId));
    }
}
