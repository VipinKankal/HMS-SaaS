package com.hms.modules.auth.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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
import com.hms.modules.auth.dto.request.RefreshRequest;
import com.hms.modules.auth.dto.request.ResetPasswordRequest;
import com.hms.modules.auth.dto.request.VerifyResetOtpRequest;
import com.hms.modules.auth.dto.response.AuthResponse;
import com.hms.modules.auth.dto.response.SessionResponse;
import com.hms.modules.auth.dto.response.LoginHistoryResponse;
import com.hms.modules.audit.repository.LoginAuditLogRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.entity.User;
import com.hms.common.web.IpLocationService;
import com.hms.modules.auth.dto.response.LoginHistoryGroupResponse;
import com.hms.modules.auth.service.AuthService;
import com.hms.modules.auth.service.TenantHostResolver;
import com.hms.modules.auth.service.TenantHostResolver.HostType;
import com.hms.common.exception.UnauthorizedException;
import jakarta.servlet.http.HttpServletRequest;
import com.hms.common.response.ApiResponse;
import com.hms.common.response.ApiErrorResponseWriter;
import com.hms.security.AuthorizationService;
import com.hms.common.web.RequestIdFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import java.security.SecureRandom;
import java.util.Base64;
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private static final SecureRandom CSRF_RANDOM = new SecureRandom();

    private final AuthService authService;
    private final AuthorizationService authorizationService;
    private final TenantHostResolver tenantHostResolver;
    private final LoginAuditLogRepository loginAuditLogs;
    private final UserRepository users;
    private final IpLocationService ipLocationService;
    private final ApiErrorResponseWriter errorWriter;

    public AuthController(AuthService authService, AuthorizationService authorizationService, TenantHostResolver tenantHostResolver,
                          LoginAuditLogRepository loginAuditLogs, UserRepository users, IpLocationService ipLocationService,
                          ApiErrorResponseWriter errorWriter) {
        this.authService = authService; this.tenantHostResolver = tenantHostResolver;
        this.authorizationService = authorizationService;
        this.loginAuditLogs = loginAuditLogs;
        this.users = users;
        this.ipLocationService = ipLocationService;
        this.errorWriter = errorWriter;
    }
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        String requestHost = httpRequest.getServerName();
        if (tenantHostResolver.classify(requestHost).type() == HostType.PLATFORM) {
            AuthResponse auth = authService.loginPlatform(request, clientIp(httpRequest), httpRequest.getHeader("User-Agent"));
            return authResponse(auth, "Login successful", requestId, httpRequest.isSecure());
        }
        UUID tenantOrganizationId = tenantHostResolver.requireKnownOrganizationForLogin(requestHost);
        if (tenantOrganizationId == null) {
            throw new UnauthorizedException("AUTH_TENANT_HOST_INVALID", "This hospital login URL is unavailable");
        }
        AuthResponse auth = authService.login(request, tenantOrganizationId, clientIp(httpRequest), httpRequest.getHeader("User-Agent"));
        return authResponse(auth, "Login successful", requestId, httpRequest.isSecure());
    }
    @GetMapping("/tenant-context")
        public ResponseEntity<ApiResponse<TenantHostResolver.TenantHostContext>> tenantContext(
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(tenantHostResolver.loginContext(httpRequest.getServerName()),
                "Tenant login context retrieved", requestId));
    }
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(
            @Valid @RequestBody(required = false) RefreshRequest request,
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        String refreshToken = request == null ? null : request.refreshToken();
        boolean fromCookie = refreshToken == null || refreshToken.isBlank();
        if (fromCookie) refreshToken = cookieValue(httpRequest, "hms-refresh-token");
        if (refreshToken == null || refreshToken.isBlank()) throw new UnauthorizedException("AUTH_REFRESH_TOKEN_INVALID", "Refresh token is invalid");
        if (fromCookie) requireCsrf(httpRequest);
        AuthResponse auth = authService.refresh(new RefreshRequest(refreshToken), httpRequest.getServerName());
        return authResponse(auth, "Token refreshed", requestId, httpRequest.isSecure());
    }
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @Valid @RequestBody(required = false) LogoutRequest request,
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        String refreshToken = request == null ? null : request.refreshToken();
        boolean fromCookie = refreshToken == null || refreshToken.isBlank();
        if (fromCookie) refreshToken = cookieValue(httpRequest, "hms-refresh-token");
        if (fromCookie && refreshToken != null && !refreshToken.isBlank()) {
            try {
                requireCsrf(httpRequest);
            } catch (UnauthorizedException failure) {
                return logoutFailure(HttpStatus.UNAUTHORIZED, failure.getMessage(), httpRequest, requestId);
            }
        }
        UUID authenticatedUserId = authorizationService.currentUserOptional()
                .map(com.hms.security.AuthenticatedUser::userId)
                .orElse(null);
        if (!fromCookie && authenticatedUserId == null) {
            return logoutFailure(HttpStatus.UNAUTHORIZED, "Authentication is required", httpRequest, requestId);
        }
        try {
            authService.logout(authenticatedUserId, new LogoutRequest(refreshToken), httpRequest.getServerName());
        } catch (UnauthorizedException failure) {
            return logoutFailure(HttpStatus.UNAUTHORIZED, failure.getMessage(), httpRequest, requestId);
        }
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, expiredRefreshCookie(httpRequest.isSecure()))
                .header(HttpHeaders.SET_COOKIE, expiredCsrfCookie(httpRequest.isSecure()))
                .body(ApiResponse.success(null, "Logged out successfully", requestId));
    }

    private ResponseEntity<ApiResponse<Void>> logoutFailure(HttpStatus status, String message,
                                                            HttpServletRequest httpRequest,
                                                            String requestId) {
        ApiResponse<Void> response = new ApiResponse<>(
                false, null, message, java.time.Instant.now(), requestId);
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, expiredRefreshCookie(httpRequest.isSecure()))
                .header(HttpHeaders.SET_COOKIE, expiredCsrfCookie(httpRequest.isSecure()))
                .body(response);
    }

    private ResponseEntity<ApiResponse<AuthResponse>> authResponse(AuthResponse auth, String message, String requestId, boolean secure) {
        String refreshToken = auth.refreshToken();
        AuthResponse clientAuth = new AuthResponse(auth.accessToken(), null, auth.tokenType(), auth.expiresIn(),
                auth.user(), auth.organization(), auth.branches(), auth.roles(), auth.permissions(), auth.features());
        String csrf = csrfToken();
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, refreshCookie(refreshToken, secure))
                .header(HttpHeaders.SET_COOKIE, csrfCookie(csrf, secure)).body(ApiResponse.success(clientAuth, message, requestId));
    }

    private static String cookieValue(HttpServletRequest request, String name) {
        if (request.getCookies() == null) return null;
        for (jakarta.servlet.http.Cookie cookie : request.getCookies()) {
            if (name.equals(cookie.getName())) return cookie.getValue();
        }
        return null;
    }

    private static void requireCsrf(HttpServletRequest request) {
        String cookie = cookieValue(request, "hms-csrf-token");
        String header = request.getHeader("X-CSRF-Token");
        if (cookie == null || header == null || !java.security.MessageDigest.isEqual(cookie.getBytes(java.nio.charset.StandardCharsets.UTF_8), header.getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
            throw new UnauthorizedException("AUTH_CSRF_INVALID", "CSRF validation failed");
        }
    }

    private static String csrfToken() {
        byte[] bytes = new byte[32]; CSRF_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String refreshCookie(String value, boolean secure) {
        return ResponseCookie.from("hms-refresh-token", value)
                .httpOnly(true).secure(secure).sameSite("Lax").path("/").maxAge(java.time.Duration.ofDays(30)).build().toString();
    }

    private static String expiredRefreshCookie(boolean secure) {
        return ResponseCookie.from("hms-refresh-token", "").httpOnly(true).secure(secure).sameSite("Lax").path("/").maxAge(java.time.Duration.ZERO).build().toString();
    }

    private static String csrfCookie(String value, boolean secure) {
        return ResponseCookie.from("hms-csrf-token", value).httpOnly(false).secure(secure).sameSite("Lax").path("/").maxAge(java.time.Duration.ofDays(30)).build().toString();
    }

    private static String expiredCsrfCookie(boolean secure) {
        return ResponseCookie.from("hms-csrf-token", "").httpOnly(false).secure(secure).sameSite("Lax").path("/").maxAge(java.time.Duration.ZERO).build().toString();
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
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        UUID tenantId = tenantHostResolver.requireKnownOrganizationForLogin(httpRequest.getServerName());
        if (tenantId == null) authService.forgotPassword(request);
        else authService.requestHospitalPasswordOtp(tenantId, request.email());
        return ResponseEntity.ok(ApiResponse.success(null,
                "If an account exists for this email, password reset instructions have been sent", requestId));
    }
    @PostMapping("/verify-reset-otp")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> verifyResetOtp(
            @Valid @RequestBody VerifyResetOtpRequest request,
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        UUID tenantId = tenantHostResolver.requireKnownOrganizationForLogin(httpRequest.getServerName());
        if (tenantId == null) throw new UnauthorizedException("AUTH_TENANT_HOST_INVALID", "Hospital URL required");
        String token = authService.verifyHospitalPasswordOtp(tenantId, request.email(), request.otp());
        return ResponseEntity.ok(ApiResponse.success(java.util.Map.of("resetToken", token, "expiresInSeconds", 600),
                "OTP verified", requestId));
    }
    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request,
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        UUID tenantId = tenantHostResolver.requireKnownOrganizationForLogin(httpRequest.getServerName());
        if (tenantId == null) authService.resetPassword(request);
        else authService.resetHospitalPassword(tenantId, request);
        return ResponseEntity.ok(ApiResponse.success(null, "Password reset successful", requestId));
    }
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
        Instant clearedBefore = users.findById(userId).map(user -> user.getLoginHistoryClearedBefore()).orElse(null);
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
                maskIp(log.getIpAddress()), safeIpLocation(log.getIpAddress()), safeUserAgent(log.getUserAgent()), log.getRequestId(), log.getCreatedAt())).toList();
        if (grouped) {
            var groups = allHistory.stream().collect(java.util.stream.Collectors.groupingBy(
                    item -> item.eventType() + "|" + item.outcome(), java.util.LinkedHashMap::new, java.util.stream.Collectors.toList()));
            var summaries = groups.values().stream().sorted((a,b) -> b.get(0).createdAt().compareTo(a.get(0).createdAt())).map(items -> {
                LoginHistoryResponse first = items.get(0);
                return new LoginHistoryGroupResponse("Current SUPER_ADMIN", first.eventType(), items.size(),
                    first.createdAt(),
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
    public void mfaSetup(HttpServletRequest httpRequest, HttpServletResponse response,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) throws Exception {
        errorWriter.write(httpRequest, response, HttpStatus.BAD_REQUEST, "MFA_DISABLED",
                "Multi-factor authentication is not enabled", List.of());
    }

    @PostMapping("/mfa/enable")
    public void mfaEnable(HttpServletRequest httpRequest, HttpServletResponse response,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) throws Exception {
        errorWriter.write(httpRequest, response, HttpStatus.BAD_REQUEST, "MFA_DISABLED",
                "Multi-factor authentication is not enabled", List.of());
    }

    private static String clientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        String xReal = request.getHeader("X-Real-IP");
        if (xReal != null && !xReal.isBlank()) {
            return xReal.trim();
        }
        return request.getRemoteAddr();
    }
}
