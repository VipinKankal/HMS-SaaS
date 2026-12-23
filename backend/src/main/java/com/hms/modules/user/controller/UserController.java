package com.hms.modules.user.controller;




import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.modules.user.dto.request.ResetPasswordRequest;
import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.user.dto.request.UserCreateRequest;
import com.hms.modules.user.dto.request.UserStatusRequest;
import com.hms.modules.user.dto.request.UserUpdateRequest;
import com.hms.modules.user.dto.response.UserResponse;
import com.hms.modules.user.service.UserAdminService;
@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserAdminService userAdminService;

    public UserController(UserAdminService userAdminService) {
        this.userAdminService = userAdminService;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<UserResponse>>> list(
            @RequestParam(required = false) UUID organizationId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) String roleCode,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                userAdminService.list(organizationId, status, branchId, roleCode, page, size),
                "Users retrieved", requestId));
    }
    @GetMapping("/{userId}")
    public ResponseEntity<ApiResponse<UserResponse>> get(
            @PathVariable UUID userId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                userAdminService.get(userId), "User retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<UserResponse>> create(
            @Valid @RequestBody UserCreateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                userAdminService.create(request), "User created", requestId));
    }
    @PutMapping("/{userId}")
    public ResponseEntity<ApiResponse<UserResponse>> update(
            @PathVariable UUID userId,
            @Valid @RequestBody UserUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        UserResponse user = userAdminService.update(userId, request);
        String message = request.email().equalsIgnoreCase(user.email())
                ? "User updated"
                : "User updated. Verify the new email address to complete the change.";
        return ResponseEntity.ok(ApiResponse.success(user, message, requestId));
    }
    @PatchMapping("/{userId}/status")
    public ResponseEntity<ApiResponse<UserResponse>> changeStatus(
            @PathVariable UUID userId,
            @Valid @RequestBody UserStatusRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                userAdminService.changeStatus(userId, request), "User status updated", requestId));
    }
    @PostMapping("/{userId}/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @PathVariable UUID userId,
            @Valid @RequestBody ResetPasswordRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        userAdminService.resetPassword(userId, request);
        return ResponseEntity.ok(ApiResponse.success(null, "Password reset", requestId));
    }
    @PostMapping("/{userId}/unlock")
    public ResponseEntity<ApiResponse<UserResponse>> unlock(
            @PathVariable UUID userId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                userAdminService.unlockAccount(userId), "User account unlocked", requestId));
    }
    @PostMapping("/{userId}/branches/{branchId}")
    public ResponseEntity<ApiResponse<UserResponse>> assignBranch(
            @PathVariable UUID userId,
            @PathVariable UUID branchId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                userAdminService.assignBranch(userId, branchId), "Branch assigned", requestId));
    }
    @DeleteMapping("/{userId}/branches/{branchId}")
    public ResponseEntity<ApiResponse<UserResponse>> removeBranch(
            @PathVariable UUID userId,
            @PathVariable UUID branchId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                userAdminService.removeBranch(userId, branchId), "Branch removed", requestId));
    }
    @PostMapping("/{userId}/departments/{departmentId}")
    public ResponseEntity<ApiResponse<UserResponse>> assignDepartment(
            @PathVariable UUID userId,
            @PathVariable UUID departmentId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                userAdminService.assignDepartment(userId, departmentId), "Department assigned", requestId));
    }
    @DeleteMapping("/{userId}/departments/{departmentId}")
    public ResponseEntity<ApiResponse<UserResponse>> removeDepartment(
            @PathVariable UUID userId,
            @PathVariable UUID departmentId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                userAdminService.removeDepartment(userId, departmentId), "Department removed", requestId));
    }
}
