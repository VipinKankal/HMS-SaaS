package com.hms.modules.auth.controller;

import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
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
import com.hms.modules.auth.service.HospitalSessionRecoveryService;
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
    private static final Logger LOG = LoggerFactory.getLogger(AuthController.class);
    private static final SecureRandom CSRF_RANDOM = new SecureRandom();
    private static final String PROTOCOL_HEADER = "X-HMS-Refresh-Protocol";
    private static final String SESSION_ID_HEADER = "X-HMS-Refresh-Session-Id";
    private static final String MIGRATION_HEADER = "X-HMS-Refresh-Migration";
    private static final String SESSION_PROTOCOL = "session-v2";
    private static final String AUTH_ROUTING_DIAGNOSTICS_PROPERTY =
            "hms.security.auth-routing-diagnostics";
    private static final String AUTH_COOKIE_SECURE_PROPERTY = "hms.security.auth-cookie-secure";
    private static final String REFRESH_COOKIE_PREFIX = "hms-hospital-refresh-";
    private static final String CSRF_COOKIE_PREFIX = "hms-hospital-csrf-";
    private static final String RECOVERY_COOKIE_PREFIX = "__Secure-hms-hospital-recovery-";
    private static final String RECOVERY_COOKIE_PATH = "/api/v1/auth/hospital/session-recovery-v2";
    private static final List<String> LEGACY_RECOVERY_COOKIE_PATHS = List.of(
            "/api/v1/auth/hospital/session-recovery/",
            "/api/v1/auth/hospital/session-recovery/logout");

    private final AuthService authService;
    private final HospitalSessionRecoveryService recoveryService;
    private final AuthorizationService authorizationService;
    private final TenantHostResolver tenantHostResolver;
    private final LoginAuditLogRepository loginAuditLogs;
    private final UserRepository users;
    private final IpLocationService ipLocationService;
    private final ApiErrorResponseWriter errorWriter;
    private final Environment environment;
    private final boolean authRoutingDiagnosticsConfigured;
    private final boolean authCookieSecure;

    public AuthController(AuthService authService, HospitalSessionRecoveryService recoveryService,
                          AuthorizationService authorizationService, TenantHostResolver tenantHostResolver,
                          LoginAuditLogRepository loginAuditLogs, UserRepository users, IpLocationService ipLocationService,
                          ApiErrorResponseWriter errorWriter, Environment environment) {
        this.authService = authService; this.recoveryService = recoveryService;
        this.tenantHostResolver = tenantHostResolver;
        this.authorizationService = authorizationService;
        this.loginAuditLogs = loginAuditLogs;
        this.users = users;
        this.ipLocationService = ipLocationService;
        this.errorWriter = errorWriter;
        this.environment = environment;
        this.authRoutingDiagnosticsConfigured = environment.getProperty(
                AUTH_ROUTING_DIAGNOSTICS_PROPERTY, Boolean.class, false);
        this.authCookieSecure = environment.getProperty(AUTH_COOKIE_SECURE_PROPERTY, Boolean.class, false);
    }
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        String requestHost = httpRequest.getServerName();
        var hostResolution = tenantHostResolver.classify(requestHost);
        boolean sessionV2HeaderMatched = SESSION_PROTOCOL.equals(httpRequest.getHeader(PROTOCOL_HEADER));
        if (isAuthRoutingDiagnosticsEnabled()) {
            LOG.info("auth.login routing normalizedHost={} hostClassification={} sessionV2HeaderMatched={}",
                    hostResolution.normalizedHost(), hostResolution.type(), sessionV2HeaderMatched);
        }
        if (hostResolution.type() == HostType.PLATFORM) {
            AuthResponse auth = authService.loginPlatform(request, clientIp(httpRequest), httpRequest.getHeader("User-Agent"));
            return authResponse(auth, "Login successful", requestId, authCookieSecure);
        }
        UUID tenantOrganizationId = tenantHostResolver.requireKnownOrganizationForLogin(requestHost);
        if (tenantOrganizationId == null) {
            throw new UnauthorizedException("AUTH_TENANT_HOST_INVALID", "This hospital login URL is unavailable");
        }
        boolean hospitalV2Protocol = isHospitalProtocol(httpRequest);
        AuthResponse auth = hospitalV2Protocol
                ? authService.loginHospitalV2(request, tenantOrganizationId, requestHost,
                        clientIp(httpRequest), httpRequest.getHeader("User-Agent"))
                : authService.login(request, tenantOrganizationId, clientIp(httpRequest),
                        httpRequest.getHeader("User-Agent"));
        return authResponse(auth, "Login successful", requestId, authCookieSecure, hospitalV2Protocol);
    }

    boolean isAuthRoutingDiagnosticsEnabled() {
        return authRoutingDiagnosticsConfigured
                && environment.acceptsProfiles(Profiles.of("dev"))
                && !environment.acceptsProfiles(Profiles.of("prod", "production"));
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
        if (isHospitalProtocol(httpRequest)) {
            return refreshHospital(request, httpRequest, requestId);
        }
        String refreshToken = request == null ? null : request.refreshToken();
        boolean fromCookie = refreshToken == null || refreshToken.isBlank();
        if (fromCookie) refreshToken = cookieValue(httpRequest, "hms-refresh-token");
        if (refreshToken == null || refreshToken.isBlank()) throw new UnauthorizedException("AUTH_REFRESH_TOKEN_INVALID", "Refresh token is invalid");
        if (fromCookie) requireCsrf(httpRequest);
        AuthResponse auth = authService.refresh(new RefreshRequest(refreshToken), httpRequest.getServerName());
        return authResponse(auth, "Token refreshed", requestId, authCookieSecure);
    }

    private ResponseEntity<ApiResponse<AuthResponse>> refreshHospital(
            RefreshRequest request, HttpServletRequest httpRequest, String requestId) {
        boolean migration = "true".equalsIgnoreCase(httpRequest.getHeader(MIGRATION_HEADER));
        String rawSessionId = httpRequest.getHeader(SESSION_ID_HEADER);
        if (migration) {
            if (request != null && request.refreshToken() != null && !request.refreshToken().isBlank()) {
                throw invalidRefreshSession();
            }
            String legacyToken = cookieValue(httpRequest, "hms-refresh-token");
            if (legacyToken == null || legacyToken.isBlank()) {
                throw new UnauthorizedException("AUTH_REFRESH_TOKEN_INVALID", "Refresh token is invalid");
            }
            requireCsrf(httpRequest);
            if (rawSessionId != null && !rawSessionId.isBlank()) {
                UUID sessionId = requiredSessionId(rawSessionId);
                AuthResponse migrated = authService.refreshHospital(
                        new RefreshRequest(legacyToken), httpRequest.getServerName(), sessionId);
                return authResponse(migrated, "Token refreshed", requestId, authCookieSecure, true);
            }
            AuthResponse migrated = authService.refresh(
                    new RefreshRequest(legacyToken), httpRequest.getServerName());
            return authResponse(migrated, "Token refreshed", requestId, authCookieSecure, true);
        }
        if (rawSessionId == null || rawSessionId.isBlank()) throw invalidRefreshSession();
        UUID sessionId = requiredSessionId(rawSessionId);
        if (request != null && request.refreshToken() != null && !request.refreshToken().isBlank()) {
            throw invalidRefreshSession();
        }
        String refreshToken = cookieValue(httpRequest, sessionRefreshCookieName(sessionId));
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new UnauthorizedException("AUTH_REFRESH_SESSION_INVALID", "Refresh session is invalid");
        }
        requireSessionCsrf(httpRequest, sessionId);
        AuthResponse auth = authService.refreshHospital(
                new RefreshRequest(refreshToken), httpRequest.getServerName(), sessionId);
        return authResponse(auth, "Token refreshed", requestId, authCookieSecure, true);
    }

    @PostMapping("/session-access")
    public ResponseEntity<ApiResponse<AuthResponse>> recoverHospitalAccess(
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        if (!isHospitalProtocol(httpRequest)) throw invalidRefreshSession();
        UUID sessionId = requiredSessionId(httpRequest.getHeader(SESSION_ID_HEADER));
        String refreshToken = cookieValue(httpRequest, sessionRefreshCookieName(sessionId));
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new UnauthorizedException("AUTH_REFRESH_SESSION_INVALID", "Refresh session is invalid");
        }
        requireSessionCsrf(httpRequest, sessionId);
        AuthResponse auth = authService.recoverHospitalAccess(
                refreshToken, httpRequest.getServerName(), sessionId);
        AuthResponse clientAuth = clientAuth(auth);
        return ResponseEntity.ok()
                .header(SESSION_ID_HEADER, sessionId.toString())
                .body(ApiResponse.success(clientAuth, "Access token recovered", requestId));
    }
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @Valid @RequestBody(required = false) LogoutRequest request,
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        if (isHospitalProtocol(httpRequest)) {
            return logoutHospitalSession(request, httpRequest, requestId);
        }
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
                .map(user -> user.userId())
                .orElse(null);
        if (!fromCookie && authenticatedUserId == null) {
            return logoutFailure(HttpStatus.UNAUTHORIZED, "Authentication is required", httpRequest, requestId);
        }
        UUID revokedSessionId;
        try {
            revokedSessionId = authService.logout(
                    authenticatedUserId, new LogoutRequest(refreshToken), httpRequest.getServerName());
        } catch (UnauthorizedException failure) {
            return logoutFailure(HttpStatus.UNAUTHORIZED, failure.getMessage(), httpRequest, requestId);
        }
        var response = ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, expiredRefreshCookie(authCookieSecure))
                .header(HttpHeaders.SET_COOKIE, expiredCsrfCookie(authCookieSecure));
        if (revokedSessionId != null
                && tenantHostResolver.classify(httpRequest.getServerName()).type() == HostType.TENANT) {
            response.header(HttpHeaders.SET_COOKIE, expiredSessionRefreshCookie(revokedSessionId, authCookieSecure));
            response.header(HttpHeaders.SET_COOKIE, expiredSessionCsrfCookie(revokedSessionId, authCookieSecure));
            expireRecoveryCookies(response, revokedSessionId);
        }
        return response.body(ApiResponse.success(null, "Logged out successfully", requestId));
    }

    private ResponseEntity<ApiResponse<Void>> logoutHospitalSession(
            LogoutRequest request, HttpServletRequest httpRequest, String requestId) {
        UUID sessionId = requiredSessionId(httpRequest.getHeader(SESSION_ID_HEADER));
        if (request != null && request.refreshToken() != null && !request.refreshToken().isBlank()) {
            throw invalidRefreshSession();
        }
        String refreshToken = cookieValue(httpRequest, sessionRefreshCookieName(sessionId));
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new UnauthorizedException("AUTH_REFRESH_SESSION_INVALID", "Refresh session is invalid");
        }
        requireSessionCsrf(httpRequest, sessionId);
        UUID authenticatedUserId = authorizationService.currentUserOptional()
                .map(user -> user.userId()).orElse(null);
        try {
            authService.logoutHospitalSession(
                    authenticatedUserId, sessionId, refreshToken, httpRequest.getServerName());
        } catch (UnauthorizedException failure) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiResponse<>(false, null, failure.getMessage(), Instant.now(), requestId));
        }
        var response = ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, expiredSessionRefreshCookie(sessionId, authCookieSecure))
                .header(HttpHeaders.SET_COOKIE, expiredSessionCsrfCookie(sessionId, authCookieSecure));
        expireRecoveryCookies(response, sessionId);
        return response.body(ApiResponse.success(null, "Logged out successfully", requestId));
    }

    @PostMapping("/hospital/session-recovery/logout")
    public ResponseEntity<ApiResponse<Void>> recoveryLogout(
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        requireRecoveryRequestHeaders(httpRequest);
        UUID sessionId = requiredSessionId(httpRequest.getHeader(SESSION_ID_HEADER));
        return processRecoveryLogout(sessionId, httpRequest, requestId);
    }

    @PostMapping("/hospital/session-recovery-v2/{sessionId}/logout")
    public ResponseEntity<ApiResponse<Void>> recoveryLogout(
            @PathVariable UUID sessionId,
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        requireRecoveryRequestHeaders(httpRequest);
        if (!sessionId.toString().equalsIgnoreCase(httpRequest.getHeader(SESSION_ID_HEADER))) {
            throw invalidRecoveryProof();
        }
        return processRecoveryLogout(sessionId, httpRequest, requestId);
    }

    private ResponseEntity<ApiResponse<Void>> processRecoveryLogout(
            UUID sessionId, HttpServletRequest httpRequest, String requestId) {
        TenantHostResolver.HostResolution host = tenantHostResolver.classify(httpRequest.getServerName());
        if (host.type() != HostType.TENANT) throw invalidRecoveryProof();
        String proof = cookieValue(httpRequest, recoveryCookieName(sessionId));
        if (proof == null || proof.isBlank()) return invalidRecoveryLogout(sessionId, requestId);
        try {
            recoveryService.revoke(sessionId, host.organizationId(), proof);
        } catch (UnauthorizedException exception) {
            return invalidRecoveryLogout(sessionId, requestId);
        }
        var response = ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, expiredSessionRefreshCookie(sessionId, authCookieSecure))
                .header(HttpHeaders.SET_COOKIE, expiredSessionCsrfCookie(sessionId, authCookieSecure));
        expireRecoveryCookies(response, sessionId);
        return response.body(ApiResponse.success(null, "Logged out successfully", requestId));
    }

    private ResponseEntity<ApiResponse<Void>> invalidRecoveryLogout(UUID sessionId, String requestId) {
        ApiResponse<Void> body = new ApiResponse<>(
                false, null, "Recovery logout could not be completed", Instant.now(), requestId);
        var response = ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.SET_COOKIE, expiredSessionRefreshCookie(sessionId, authCookieSecure))
                .header(HttpHeaders.SET_COOKIE, expiredSessionCsrfCookie(sessionId, authCookieSecure));
        expireRecoveryCookies(response, sessionId);
        return response.body(body);
    }

    private static void requireRecoveryRequestHeaders(HttpServletRequest request) {
        String origin = request.getHeader("Origin");
        String expected = request.getScheme() + "://" + request.getServerName();
        int port = request.getServerPort();
        if (("http".equalsIgnoreCase(request.getScheme()) && port != 80)
                || ("https".equalsIgnoreCase(request.getScheme()) && port != 443)) {
            expected += ":" + port;
        }
        if (origin == null || !expected.equalsIgnoreCase(origin)) throw invalidRecoveryProof();
        if (!"same-origin".equalsIgnoreCase(request.getHeader("Sec-Fetch-Site"))) {
            throw invalidRecoveryProof();
        }
        String fetchMode = request.getHeader("Sec-Fetch-Mode");
        if (!"same-origin".equalsIgnoreCase(fetchMode)
                && !"cors".equalsIgnoreCase(fetchMode)) {
            throw invalidRecoveryProof();
        }
    }

    private static UnauthorizedException invalidRecoveryProof() {
        return new UnauthorizedException(
                "AUTH_RECOVERY_PROOF_INVALID",
                "Recovery logout could not be completed");
    }

    private ResponseEntity<ApiResponse<Void>> logoutFailure(HttpStatus status, String message,
                                                            HttpServletRequest httpRequest,
                                                            String requestId) {
        ApiResponse<Void> response = new ApiResponse<>(
                false, null, message, java.time.Instant.now(), requestId);
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, expiredRefreshCookie(authCookieSecure))
                .header(HttpHeaders.SET_COOKIE, expiredCsrfCookie(authCookieSecure))
                .body(response);
    }

    private ResponseEntity<ApiResponse<AuthResponse>> authResponse(
            AuthResponse auth, String message, String requestId, boolean secure) {
        return authResponse(auth, message, requestId, secure, false);
    }

    private ResponseEntity<ApiResponse<AuthResponse>> authResponse(
            AuthResponse auth, String message, String requestId, boolean secure, boolean hospitalProtocol) {
        String refreshToken = auth.refreshToken();
        AuthResponse clientAuth = clientAuth(auth);
        String csrf = csrfToken();
        if (hospitalProtocol) {
            UUID sessionId = auth.sessionId();
            if (sessionId == null) throw new IllegalStateException("Hospital auth response is missing its session ID");
            var response = ResponseEntity.ok()
                    .header(SESSION_ID_HEADER, sessionId.toString())
                    .header(HttpHeaders.SET_COOKIE, sessionRefreshCookie(sessionId, refreshToken, secure))
                    .header(HttpHeaders.SET_COOKIE, sessionCsrfCookie(sessionId, csrf, secure));
            expireHistoricalRecoveryCookies(response, sessionId);
            if (auth.recoverySecret() != null && auth.recoveryExpiresAt() != null) {
                response.header(HttpHeaders.SET_COOKIE,
                        recoveryCookie(sessionId, auth.recoverySecret(), auth.recoveryExpiresAt()));
            }
            for (UUID revokedSessionId : auth.revokedSessionIds()) {
                response.header(HttpHeaders.SET_COOKIE, expiredSessionRefreshCookie(revokedSessionId, secure));
                response.header(HttpHeaders.SET_COOKIE, expiredSessionCsrfCookie(revokedSessionId, secure));
                expireRecoveryCookies(response, revokedSessionId);
            }
            return response.body(ApiResponse.success(clientAuth, message, requestId));
        }
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, refreshCookie(refreshToken, secure))
                .header(HttpHeaders.SET_COOKIE, csrfCookie(csrf, secure))
                .body(ApiResponse.success(clientAuth, message, requestId));
    }

    private static AuthResponse clientAuth(AuthResponse auth) {
        return new AuthResponse(auth.accessToken(), null, auth.tokenType(), auth.expiresIn(),
                auth.user(), auth.organization(), auth.branches(), auth.roles(), auth.permissions(),
                auth.features(), auth.sessionId(), auth.revokedSessionIds(), null, null);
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

    private static void requireSessionCsrf(HttpServletRequest request, UUID sessionId) {
        String cookie = cookieValue(request, sessionCsrfCookieName(sessionId));
        String header = request.getHeader("X-CSRF-Token");
        if (cookie == null || header == null || !java.security.MessageDigest.isEqual(
                cookie.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                header.getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
            throw new UnauthorizedException("AUTH_CSRF_INVALID", "CSRF validation failed");
        }
    }

    private boolean isHospitalProtocol(HttpServletRequest request) {
        return tenantHostResolver.classify(request.getServerName()).type() == HostType.TENANT
                && SESSION_PROTOCOL.equals(request.getHeader(PROTOCOL_HEADER));
    }

    private static UUID requiredSessionId(String value) {
        try {
            if (value == null || value.isBlank()) throw invalidRefreshSession();
            UUID sessionId = UUID.fromString(value);
            if (!sessionId.toString().equals(value)) throw invalidRefreshSession();
            return sessionId;
        } catch (IllegalArgumentException exception) {
            throw invalidRefreshSession();
        }
    }

    private static UnauthorizedException invalidRefreshSession() {
        return new UnauthorizedException("AUTH_REFRESH_SESSION_INVALID", "Refresh session is invalid");
    }

    private static String sessionRefreshCookieName(UUID sessionId) {
        return REFRESH_COOKIE_PREFIX + sessionId;
    }

    private static String sessionCsrfCookieName(UUID sessionId) {
        return CSRF_COOKIE_PREFIX + sessionId;
    }

    private static String sessionRefreshCookie(UUID sessionId, String value, boolean secure) {
        return ResponseCookie.from(sessionRefreshCookieName(sessionId), value)
                .httpOnly(true).secure(secure).sameSite("Lax").path("/")
                .maxAge(java.time.Duration.ofDays(30)).build().toString();
    }

    private static String sessionCsrfCookie(UUID sessionId, String value, boolean secure) {
        return ResponseCookie.from(sessionCsrfCookieName(sessionId), value)
                .httpOnly(false).secure(secure).sameSite("Lax").path("/")
                .maxAge(java.time.Duration.ofDays(30)).build().toString();
    }

    private static String expiredSessionRefreshCookie(UUID sessionId, boolean secure) {
        return ResponseCookie.from(sessionRefreshCookieName(sessionId), "")
                .httpOnly(true).secure(secure).sameSite("Lax").path("/")
                .maxAge(java.time.Duration.ZERO).build().toString();
    }

    private static String expiredSessionCsrfCookie(UUID sessionId, boolean secure) {
        return ResponseCookie.from(sessionCsrfCookieName(sessionId), "")
                .httpOnly(false).secure(secure).sameSite("Lax").path("/")
                .maxAge(java.time.Duration.ZERO).build().toString();
    }

    private static String recoveryCookieName(UUID sessionId) {
        return RECOVERY_COOKIE_PREFIX + sessionId;
    }

    private static String recoveryCookie(UUID sessionId, String value, Instant expiresAt) {
        long seconds = java.time.Duration.between(Instant.now(), expiresAt).getSeconds();
        return ResponseCookie.from(recoveryCookieName(sessionId), value)
                .httpOnly(true).secure(true).sameSite("Strict")
                .path(recoveryCookiePath(sessionId))
                .maxAge(java.time.Duration.ofSeconds(Math.max(1, seconds)))
                .build().toString();
    }

    private static String expiredRecoveryCookie(UUID sessionId, String path) {
        return ResponseCookie.from(recoveryCookieName(sessionId), "")
                .httpOnly(true).secure(true).sameSite("Strict")
                .path(path)
                .maxAge(java.time.Duration.ZERO).build().toString();
    }

    private static String recoveryCookiePath(UUID sessionId) {
        return RECOVERY_COOKIE_PATH + "/" + sessionId + "/logout";
    }

    private static void expireRecoveryCookies(ResponseEntity.BodyBuilder response, UUID sessionId) {
        response.header(HttpHeaders.SET_COOKIE,
                expiredRecoveryCookie(sessionId, recoveryCookiePath(sessionId)));
        expireHistoricalRecoveryCookies(response, sessionId);
    }

    private static void expireHistoricalRecoveryCookies(ResponseEntity.BodyBuilder response, UUID sessionId) {
        LEGACY_RECOVERY_COOKIE_PATHS.forEach(path ->
                response.header(HttpHeaders.SET_COOKIE, expiredRecoveryCookie(sessionId, path)));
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
        if (tenantId == null) {
            authService.forgotPassword(new ForgotPasswordRequest(request.email(), null));
        } else {
            authService.requestHospitalPasswordOtp(tenantId, request.email());
        }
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
        String rawSessionId = httpRequest.getHeader(SESSION_ID_HEADER);
        UUID sessionId = rawSessionId == null ? null : requiredSessionId(rawSessionId);
        com.hms.modules.user.service.PasswordResetService.HospitalReauthResult result;
        if (sessionId == null) {
            String resetToken = authService.verifyHospitalPasswordOtp(tenantId, request.email(), request.otp());
            return ResponseEntity.ok(ApiResponse.success(
                    java.util.Map.of("resetToken", resetToken, "expiresInSeconds", 600),
                    "OTP verified", requestId));
        }
        com.hms.security.AuthenticatedUser authenticated = authorizationService.currentUser();
        if (authenticated.hasRole("SUPER_ADMIN")
                || !tenantId.equals(authenticated.organizationId())
                || !sessionId.equals(authenticated.sessionId())) {
            throw new UnauthorizedException("AUTH_RECOVERY_REAUTH_REQUIRED",
                    "Authenticated Hospital session is required");
        }
        result = authService.verifyHospitalPasswordOtpForRecovery(
                tenantId, request.email(), request.otp(), authenticated.userId(), sessionId);
        var response = ResponseEntity.ok();
        if (sessionId != null && result.recovery() != null) {
            response.header(HttpHeaders.SET_COOKIE,
                    recoveryCookie(sessionId, result.recovery().secret(), result.recovery().expiresAt()));
        }
        return response.body(ApiResponse.success(
                java.util.Map.of("recoveryEnabled", true),
                "Browser session recovery enabled", requestId));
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
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authService.revokeSession(authorizationService.currentUserId(), sessionId);
        var response = ResponseEntity.ok();
        if (tenantHostResolver.classify(httpRequest.getServerName()).type() == HostType.TENANT) {
            response.header(HttpHeaders.SET_COOKIE, expiredSessionRefreshCookie(sessionId, authCookieSecure));
            response.header(HttpHeaders.SET_COOKIE, expiredSessionCsrfCookie(sessionId, authCookieSecure));
            expireRecoveryCookies(response, sessionId);
        }
        return response.body(ApiResponse.success(null, "Session revoked", requestId));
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
