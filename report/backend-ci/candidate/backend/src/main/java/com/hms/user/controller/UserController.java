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
@io.swagger.v3.oas.annotations.tags.Tag(name = "Users")
@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserAdminService userAdminService;

    public UserController(UserAdminService userAdminService) {
        this.userAdminService = userAdminService;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list User", description = "list User. Service authorization checks include USER_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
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
    @io.swagger.v3.oas.annotations.Operation(summary = "get User", description = "get User. Service authorization checks include USER_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{userId}")
    public ResponseEntity<ApiResponse<UserResponse>> get(
            @PathVariable UUID userId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                userAdminService.get(userId), "User retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create User", description = "create User. Service authorization checks include USER_CREATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<UserResponse>> create(
            @Valid @RequestBody UserCreateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                userAdminService.create(request), "User created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "update User", description = "update User. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PutMapping("/{userId}")
    public ResponseEntity<ApiResponse<UserResponse>> update(
            @PathVariable UUID userId,
            @Valid @RequestBody UserUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                userAdminService.update(userId, request), "User updated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "change Status User", description = "change Status User. Service authorization checks include INACTIVE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PatchMapping("/{userId}/status")
    public ResponseEntity<ApiResponse<UserResponse>> changeStatus(
            @PathVariable UUID userId,
            @Valid @RequestBody UserStatusRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                userAdminService.changeStatus(userId, request), "User status updated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "reset Password User", description = "reset Password User. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{userId}/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @PathVariable UUID userId,
            @Valid @RequestBody ResetPasswordRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        userAdminService.resetPassword(userId, request);
        return ResponseEntity.ok(ApiResponse.success(null, "Password reset", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "unlock User", description = "unlock User. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{userId}/unlock")
    public ResponseEntity<ApiResponse<UserResponse>> unlock(
            @PathVariable UUID userId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                userAdminService.unlockAccount(userId), "User account unlocked", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "assign Branch User", description = "assign Branch User. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{userId}/branches/{branchId}")
    public ResponseEntity<ApiResponse<UserResponse>> assignBranch(
            @PathVariable UUID userId,
            @PathVariable UUID branchId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                userAdminService.assignBranch(userId, branchId), "Branch assigned", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "remove Branch User", description = "remove Branch User. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @DeleteMapping("/{userId}/branches/{branchId}")
    public ResponseEntity<ApiResponse<UserResponse>> removeBranch(
            @PathVariable UUID userId,
            @PathVariable UUID branchId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                userAdminService.removeBranch(userId, branchId), "Branch removed", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "assign Department User", description = "assign Department User. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{userId}/departments/{departmentId}")
    public ResponseEntity<ApiResponse<UserResponse>> assignDepartment(
            @PathVariable UUID userId,
            @PathVariable UUID departmentId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                userAdminService.assignDepartment(userId, departmentId), "Department assigned", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "remove Department User", description = "remove Department User. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @DeleteMapping("/{userId}/departments/{departmentId}")
    public ResponseEntity<ApiResponse<UserResponse>> removeDepartment(
            @PathVariable UUID userId,
            @PathVariable UUID departmentId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                userAdminService.removeDepartment(userId, departmentId), "Department removed", requestId));
    }
}
