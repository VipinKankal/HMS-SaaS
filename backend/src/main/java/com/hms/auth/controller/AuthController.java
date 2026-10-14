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
import com.hms.common.response.ApiResponse;
import com.hms.common.security.AuthorizationService;
import com.hms.common.web.RequestIdFilter;
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthorizationService authorizationService;

    public AuthController(AuthService authService, AuthorizationService authorizationService) {
        this.authService = authService;
        this.authorizationService = authorizationService;
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @Valid @RequestBody LoginRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                authService.login(request), "Login successful", requestId));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(
            @Valid @RequestBody RefreshRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                authService.refresh(request), "Token refreshed", requestId));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @Valid @RequestBody LogoutRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.logout(authorizationService.currentUserId(), request);
        return ResponseEntity.ok(ApiResponse.success(null, "Logout successful", requestId));
    }

    @PostMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.changePassword(authorizationService.currentUserId(), request);
        return ResponseEntity.ok(ApiResponse.success(null, "Password changed", requestId));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.forgotPassword(request);
        return ResponseEntity.ok(ApiResponse.success(null,
                "If an account exists for this email, a password reset link has been sent", requestId));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.success(null, "Password reset successful", requestId));
    }

    @GetMapping("/sessions")
    public ResponseEntity<ApiResponse<List<SessionResponse>>> sessions(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                authService.sessions(authorizationService.currentUserId()), "Active sessions", requestId));
    }

    @DeleteMapping("/sessions/{sessionId}")
    public ResponseEntity<ApiResponse<Void>> revokeSession(
            @PathVariable UUID sessionId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.revokeSession(authorizationService.currentUserId(), sessionId);
        return ResponseEntity.ok(ApiResponse.success(null, "Session revoked", requestId));
    }

    @PostMapping("/logout-all")
    public ResponseEntity<ApiResponse<Void>> logoutAll(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.logoutAll(authorizationService.currentUserId());
        return ResponseEntity.ok(ApiResponse.success(null, "All sessions revoked", requestId));
    }

    @PostMapping("/mfa/setup")
    public ResponseEntity<ApiResponse<MfaSetupResponse>> setupMfa(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                authService.setupMfa(authorizationService.currentUserId()),
                "Multi-factor authentication setup started", requestId));
    }

    @PostMapping("/mfa/enable")
    public ResponseEntity<ApiResponse<Void>> enableMfa(
            @Valid @RequestBody MfaCodeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.enableMfa(authorizationService.currentUserId(), request.code());
        return ResponseEntity.ok(ApiResponse.success(null, "Multi-factor authentication enabled", requestId));
    }

    @PostMapping("/mfa/disable")
    public ResponseEntity<ApiResponse<Void>> disableMfa(
            @Valid @RequestBody MfaCodeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.disableMfa(authorizationService.currentUserId(), request.code());
        return ResponseEntity.ok(ApiResponse.success(null, "Multi-factor authentication disabled", requestId));
    }

    @PostMapping("/mfa/recovery-codes")
    public ResponseEntity<ApiResponse<MfaRecoveryCodesResponse>> generateRecoveryCodes(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                authService.generateRecoveryCodes(authorizationService.currentUserId()),
                "Recovery codes generated", requestId));
    }
}
