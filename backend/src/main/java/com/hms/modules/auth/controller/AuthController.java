package com.hms.modules.auth.controller;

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
import java.time.Instant;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.hms.modules.auth.dto.request.ChangePasswordRequest;
import com.hms.modules.auth.dto.request.ForgotPasswordRequest;
import com.hms.modules.auth.dto.request.LoginRequest;
import com.hms.modules.auth.dto.request.LogoutRequest;
import com.hms.modules.auth.dto.request.MfaCodeRequest;
import com.hms.modules.auth.dto.request.RefreshRequest;
import com.hms.modules.auth.dto.request.ResetPasswordRequest;
import com.hms.modules.auth.dto.response.AuthResponse;
import com.hms.modules.auth.dto.response.MfaRecoveryCodesResponse;
import com.hms.modules.auth.dto.response.MfaSetupResponse;
import com.hms.modules.auth.dto.response.SessionResponse;
import com.hms.modules.auth.dto.response.LoginHistoryResponse;
import com.hms.modules.audit.repository.LoginAuditLogRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.entity.User;
import com.hms.common.web.IpLocationService;
import com.hms.modules.auth.dto.response.LoginHistoryGroupResponse;
import com.hms.modules.auth.service.AuthService;
import com.hms.modules.auth.service.TenantHostResolver;
import jakarta.servlet.http.HttpServletRequest;
import com.hms.common.response.ApiResponse;
import com.hms.security.AuthorizationService;
import com.hms.common.web.RequestIdFilter;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Authentication")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthorizationService authorizationService;
    private final TenantHostResolver tenantHostResolver;
    private final LoginAuditLogRepository loginAuditLogs;
    private final UserRepository users;
    private final IpLocationService ipLocationService;

    public AuthController(AuthService authService, AuthorizationService authorizationService, TenantHostResolver tenantHostResolver,
                          LoginAuditLogRepository loginAuditLogs, UserRepository users, IpLocationService ipLocationService) {
        this.authService = authService; this.tenantHostResolver = tenantHostResolver;
        this.authorizationService = authorizationService;
        this.loginAuditLogs = loginAuditLogs;
        this.users = users;
        this.ipLocationService = ipLocationService;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "login Auth", description = "login Auth.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                authService.login(request, tenantHostResolver.requireKnownOrganizationForLogin(httpRequest.getServerName())), "Login successful", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "tenant Context Auth", description = "tenant Context Auth. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/tenant-context")
        public ResponseEntity<ApiResponse<TenantHostResolver.TenantHostContext>> tenantContext(
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(tenantHostResolver.loginContext(httpRequest.getServerName()),
                "Tenant login context retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "refresh Auth", description = "refresh Auth.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(
            @Valid @RequestBody RefreshRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                authService.refresh(request), "Token refreshed", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "logout Auth", description = "logout Auth. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @Valid @RequestBody LogoutRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.logout(authorizationService.currentUserId(), request);
        return ResponseEntity.ok(ApiResponse.success(null, "Logout successful", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "change Password Auth", description = "change Password Auth. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.changePassword(authorizationService.currentUserId(), request);
        return ResponseEntity.ok(ApiResponse.success(null, "Password changed", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "forgot Password Auth", description = "forgot Password Auth.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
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
    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.success(null, "Password reset successful", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "sessions Auth", description = "sessions Auth. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/sessions")
    public ResponseEntity<ApiResponse<List<SessionResponse>>> sessions(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        UUID currentSessionId = null;
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwt) {
            String value = jwt.getToken().getClaimAsString("sessionId");
            if (value != null) currentSessionId = UUID.fromString(value);
        }
        return ResponseEntity.ok(ApiResponse.success(
                authService.sessions(authorizationService.currentUserId(), currentSessionId).stream().map(session ->
                        new SessionResponse(session.id(), session.createdAt(), session.expiresAt(), session.lastUsedAt(), session.ipAddress(),
                                ipLocationService.resolve(session.ipAddress()), session.userAgent(), session.current())).toList(),
                "Active sessions", requestId));
    }

    @GetMapping("/login-history")
    public ResponseEntity<ApiResponse<?>> loginHistory(
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String eventType, @RequestParam(required = false) String status,
            @RequestParam(required = false) String from, @RequestParam(required = false) String to,
            @RequestParam(defaultValue = "true") boolean grouped,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorizationService.requireRole("SUPER_ADMIN");
        if (page < 0 || size < 1 || size > 50) throw new IllegalArgumentException("Invalid pagination");
        Boolean parsedSuccess = null;
        if (status != null && !status.isBlank()) {
            if ("SUCCESS".equalsIgnoreCase(status)) parsedSuccess = true;
            else if ("FAILURE".equalsIgnoreCase(status)) parsedSuccess = false;
            else throw new IllegalArgumentException("Invalid status");
        }
        final Boolean success = parsedSuccess;
        String normalizedEvent = eventType == null || eventType.isBlank() ? null : eventType.trim().toUpperCase();
        Instant fromInstant = from == null || from.isBlank() ? null : Instant.parse(from);
        Instant toInstant = to == null || to.isBlank() ? null : Instant.parse(to);
        if (fromInstant == null && toInstant == null) fromInstant = Instant.now().minus(30, java.time.temporal.ChronoUnit.DAYS);
        final Instant filterFrom = fromInstant;
        final Instant filterTo = toInstant;
        UUID userId = authorizationService.currentUserId();
        Instant clearedBefore = users.findById(userId).map(User::getLoginHistoryClearedBefore).orElse(null);
        Specification<com.hms.modules.audit.entity.LoginAuditLog> filter = (root, query, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            predicates.add(cb.equal(root.get("userId"), userId));
            if (clearedBefore != null) predicates.add(cb.greaterThan(root.<Instant>get("createdAt"), clearedBefore));
            if (normalizedEvent != null) predicates.add(cb.equal(root.get("eventType"), normalizedEvent));
            if (success != null) predicates.add(cb.equal(root.get("success"), success));
            if (filterFrom != null) predicates.add(cb.greaterThanOrEqualTo(root.<Instant>get("createdAt"), filterFrom));
            if (filterTo != null) predicates.add(cb.lessThanOrEqualTo(root.<Instant>get("createdAt"), filterTo));
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
        var allHistory = loginAuditLogs.findAll(filter, Sort.by(Sort.Direction.DESC, "createdAt")).stream().map(log -> new LoginHistoryResponse(log.getId(), log.getEventType(),
                Boolean.TRUE.equals(log.getSuccess()) ? "SUCCESS" : "FAILURE", log.getFailureReason(),
                log.getIpAddress(), safeIpLocation(log.getIpAddress()), safeUserAgent(log.getUserAgent()), log.getRequestId(), log.getCreatedAt())).toList();
        if (grouped) {
            var groups = allHistory.stream().collect(java.util.stream.Collectors.groupingBy(
                    item -> item.eventType() + "|" + item.outcome(), java.util.LinkedHashMap::new, java.util.stream.Collectors.toList()));
            var summaries = groups.values().stream().sorted((a,b) -> b.get(0).createdAt().compareTo(a.get(0).createdAt())).map(items -> {
                LoginHistoryResponse first = items.get(0);
                return new LoginHistoryGroupResponse("Current SUPER_ADMIN", first.eventType(), items.size(),
                        items.stream().map(LoginHistoryResponse::createdAt).max(Instant::compareTo).orElse(first.createdAt()),
                        first.outcome(), first.eventType(), items);
            }).toList();
            int start = Math.min(page * size, summaries.size());
            int end = Math.min(start + size, summaries.size());
            return ResponseEntity.ok(ApiResponse.success(new org.springframework.data.domain.PageImpl<>(summaries.subList(start, end),
                    PageRequest.of(page, size), summaries.size()), "Login history summary retrieved", requestId));
        }
        int start = Math.min(page * size, allHistory.size());
        int end = Math.min(start + size, allHistory.size());
        return ResponseEntity.ok(ApiResponse.success(new org.springframework.data.domain.PageImpl<>(allHistory.subList(start, end), PageRequest.of(page, size), allHistory.size()), "Login history retrieved", requestId));
    }

    @PostMapping("/login-history/clear")
    public ResponseEntity<ApiResponse<Void>> clearLoginHistory(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorizationService.requireRole("SUPER_ADMIN");
        User user = users.findById(authorizationService.currentUserId())
                .orElseThrow(() -> new IllegalArgumentException("Authenticated user not found"));
        user.setLoginHistoryClearedBefore(Instant.now());
        users.save(user);
        return ResponseEntity.ok(ApiResponse.success(null, "Login history cleared", requestId));
    }

    private static String maskIp(String ip) {
        if (ip == null || ip.isBlank()) return null;
        return ip;
    }

    private static String safeUserAgent(String value) {
        if (value == null || value.isBlank()) return null;
        return value.length() > 180 ? value.substring(0, 180) : value;
    }

    private String safeIpLocation(String ip) {
        try {
            return ipLocationService.resolve(ip);
        } catch (RuntimeException ignored) {
            return "Location unavailable";
        }
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "revoke Session Auth", description = "revoke Session Auth. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @DeleteMapping("/sessions/{sessionId}")
    public ResponseEntity<ApiResponse<Void>> revokeSession(
            @PathVariable UUID sessionId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.revokeSession(authorizationService.currentUserId(), sessionId);
        return ResponseEntity.ok(ApiResponse.success(null, "Session revoked", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "logout All Auth", description = "logout All Auth. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/logout-all")
    public ResponseEntity<ApiResponse<Void>> logoutAll(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.logoutAll(authorizationService.currentUserId());
        return ResponseEntity.ok(ApiResponse.success(null, "All sessions revoked", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "setup Mfa Auth", description = "setup Mfa Auth. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/mfa/setup")
    public ResponseEntity<ApiResponse<MfaSetupResponse>> setupMfa(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                authService.setupMfa(authorizationService.currentUserId()),
                "Multi-factor authentication setup started", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "enable Mfa Auth", description = "enable Mfa Auth. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/mfa/enable")
    public ResponseEntity<ApiResponse<Void>> enableMfa(
            @Valid @RequestBody MfaCodeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.enableMfa(authorizationService.currentUserId(), request.code());
        return ResponseEntity.ok(ApiResponse.success(null, "Multi-factor authentication enabled", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "disable Mfa Auth", description = "disable Mfa Auth. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/mfa/disable")
    public ResponseEntity<ApiResponse<Void>> disableMfa(
            @Valid @RequestBody MfaCodeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.disableMfa(authorizationService.currentUserId(), request.code());
        return ResponseEntity.ok(ApiResponse.success(null, "Multi-factor authentication disabled", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "generate Recovery Codes Auth", description = "generate Recovery Codes Auth. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/mfa/recovery-codes")
    public ResponseEntity<ApiResponse<MfaRecoveryCodesResponse>> generateRecoveryCodes(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                authService.generateRecoveryCodes(authorizationService.currentUserId()),
                "Recovery codes generated", requestId));
    }
}
