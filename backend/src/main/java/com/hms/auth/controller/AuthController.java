package com.hms.auth.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import com.hms.auth.dto.request.ChangePasswordRequest;
import com.hms.auth.dto.request.ForgotPasswordRequest;
import com.hms.auth.dto.request.LoginRequest;
import com.hms.auth.dto.request.LogoutRequest;
import com.hms.auth.dto.request.MfaCodeRequest;
import com.hms.auth.dto.request.RefreshRequest;
import com.hms.auth.dto.request.ResetPasswordRequest;
import com.hms.auth.dto.response.AuthResponse;
import com.hms.auth.dto.response.MfaRecoveryCodesResponse;
import com.hms.auth.dto.response.MfaSetupResponse;
import com.hms.auth.dto.response.SessionResponse;
import com.hms.auth.service.AuthService;
import com.hms.auth.service.TenantHostResolver;
import jakarta.servlet.http.HttpServletRequest;
import com.hms.common.response.ApiResponse;
import com.hms.common.security.AuthorizationService;
import com.hms.common.web.RequestIdFilter;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Shared - Authentication")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthorizationService authorizationService;
    private final TenantHostResolver tenantHostResolver;

    public AuthController(AuthService authService, AuthorizationService authorizationService, TenantHostResolver tenantHostResolver) {
        this.authService = authService; this.tenantHostResolver = tenantHostResolver;
        this.authorizationService = authorizationService;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "login Auth", description = "login Auth.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "Shared - Authentication")
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                authService.login(request, tenantHostResolver.requireKnownOrganizationForLogin(httpRequest.getServerName())), "Login successful", requestId));
    }

    @GetMapping("/tenant-context")
    public ResponseEntity<ApiResponse<TenantHostResolver.TenantHostContext>> tenantContext(
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(tenantHostResolver.loginContext(httpRequest.getServerName()),
                "Tenant login context retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "refresh Auth", description = "refresh Auth.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "Shared - Authentication")
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(
            @Valid @RequestBody RefreshRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                authService.refresh(request), "Token refreshed", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "logout Auth", description = "logout Auth. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "Shared - Authentication")
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @Valid @RequestBody LogoutRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.logout(authorizationService.currentUserId(), request);
        return ResponseEntity.ok(ApiResponse.success(null, "Logout successful", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "change Password Auth", description = "change Password Auth. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "Shared - Authentication")
    @PostMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.changePassword(authorizationService.currentUserId(), request);
        return ResponseEntity.ok(ApiResponse.success(null, "Password changed", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "forgot Password Auth", description = "forgot Password Auth.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "Shared - Authentication")
    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.forgotPassword(request);
        return ResponseEntity.ok(ApiResponse.success(null,
                "If an account exists for this email, a password reset link has been sent", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "reset Password Auth", description = "reset Password Auth.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "Shared - Authentication")
    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.success(null, "Password reset successful", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "sessions Auth", description = "sessions Auth. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "Shared - Authentication")
    @GetMapping("/sessions")
    public ResponseEntity<ApiResponse<List<SessionResponse>>> sessions(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                authService.sessions(authorizationService.currentUserId()), "Active sessions", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "revoke Session Auth", description = "revoke Session Auth. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "Shared - Authentication")
    @DeleteMapping("/sessions/{sessionId}")
    public ResponseEntity<ApiResponse<Void>> revokeSession(
            @PathVariable UUID sessionId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.revokeSession(authorizationService.currentUserId(), sessionId);
        return ResponseEntity.ok(ApiResponse.success(null, "Session revoked", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "logout All Auth", description = "logout All Auth. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "Shared - Authentication")
    @PostMapping("/logout-all")
    public ResponseEntity<ApiResponse<Void>> logoutAll(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.logoutAll(authorizationService.currentUserId());
        return ResponseEntity.ok(ApiResponse.success(null, "All sessions revoked", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "setup Mfa Auth", description = "setup Mfa Auth. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "Shared - Authentication")
    @PostMapping("/mfa/setup")
    public ResponseEntity<ApiResponse<MfaSetupResponse>> setupMfa(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                authService.setupMfa(authorizationService.currentUserId()),
                "Multi-factor authentication setup started", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "enable Mfa Auth", description = "enable Mfa Auth. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "Shared - Authentication")
    @PostMapping("/mfa/enable")
    public ResponseEntity<ApiResponse<Void>> enableMfa(
            @Valid @RequestBody MfaCodeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.enableMfa(authorizationService.currentUserId(), request.code());
        return ResponseEntity.ok(ApiResponse.success(null, "Multi-factor authentication enabled", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "disable Mfa Auth", description = "disable Mfa Auth. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "Shared - Authentication")
    @PostMapping("/mfa/disable")
    public ResponseEntity<ApiResponse<Void>> disableMfa(
            @Valid @RequestBody MfaCodeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.disableMfa(authorizationService.currentUserId(), request.code());
        return ResponseEntity.ok(ApiResponse.success(null, "Multi-factor authentication disabled", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "generate Recovery Codes Auth", description = "generate Recovery Codes Auth. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "Shared - Authentication")
    @PostMapping("/mfa/recovery-codes")
    public ResponseEntity<ApiResponse<MfaRecoveryCodesResponse>> generateRecoveryCodes(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                authService.generateRecoveryCodes(authorizationService.currentUserId()),
                "Recovery codes generated", requestId));
    }
}
