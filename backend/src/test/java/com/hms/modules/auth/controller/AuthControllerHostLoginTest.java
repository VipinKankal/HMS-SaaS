package com.hms.modules.auth.controller;

import com.hms.common.exception.UnauthorizedException;
import com.hms.common.response.ApiErrorResponseWriter;
import com.hms.common.web.IpLocationService;
import com.hms.modules.audit.repository.LoginAuditLogRepository;
import com.hms.modules.auth.dto.request.LoginRequest;
import com.hms.modules.auth.dto.request.VerifyResetOtpRequest;
import com.hms.modules.auth.dto.response.AuthResponse;
import com.hms.modules.auth.dto.response.AuthUserSummary;
import com.hms.modules.auth.service.AuthService;
import com.hms.modules.user.service.PasswordResetService;
import com.hms.modules.auth.service.TenantHostResolver;
import com.hms.modules.auth.service.TenantHostResolver.HostResolution;
import com.hms.modules.auth.service.TenantHostResolver.HostType;
import com.hms.modules.user.repository.UserRepository;
import com.hms.security.AuthorizationService;
import com.hms.security.AuthenticatedUser;
import com.hms.security.ProductCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerHostLoginTest {
        private AuthService authService;
        private TenantHostResolver resolver;
        private AuthorizationService authorizationService;
        private AuthController controller;
        private MockMvc mockMvc;

        @BeforeEach
        void setUp() {
                authService = mock(AuthService.class);
                resolver = mock(TenantHostResolver.class);
                authorizationService = mock(AuthorizationService.class);
                controller = new AuthController(authService,
                                mock(com.hms.modules.auth.service.HospitalSessionRecoveryService.class),
                                authorizationService, resolver, mock(LoginAuditLogRepository.class),
                                mock(UserRepository.class), mock(IpLocationService.class),
                                mock(ApiErrorResponseWriter.class), new MockEnvironment());
                mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        }

        @Test
        void authRoutingDiagnosticIsDisabledWhenPropertyIsUnset() {
                assertThat(controller.isAuthRoutingDiagnosticsEnabled()).isFalse();
        }

        @Test
        void authRoutingDiagnosticRequiresTheDevProfileAndExplicitProperty() {
                MockEnvironment developmentEnvironment = new MockEnvironment();
                developmentEnvironment.setActiveProfiles("dev");
                developmentEnvironment.setProperty("hms.security.auth-routing-diagnostics", "true");
                AuthController developmentController = new AuthController(authService,
                                mock(com.hms.modules.auth.service.HospitalSessionRecoveryService.class),
                                authorizationService,
                                resolver, mock(LoginAuditLogRepository.class), mock(UserRepository.class),
                                mock(IpLocationService.class), mock(ApiErrorResponseWriter.class),
                                developmentEnvironment);

                assertThat(developmentController.isAuthRoutingDiagnosticsEnabled()).isTrue();
        }

        @Test
        void authRoutingDiagnosticCannotBeEnabledInProduction() {
                MockEnvironment productionEnvironment = new MockEnvironment();
                productionEnvironment.setActiveProfiles("prod");
                productionEnvironment.setProperty("hms.security.auth-routing-diagnostics", "true");
                AuthController productionController = new AuthController(authService,
                                mock(com.hms.modules.auth.service.HospitalSessionRecoveryService.class),
                                authorizationService,
                                resolver, mock(LoginAuditLogRepository.class), mock(UserRepository.class),
                                mock(IpLocationService.class), mock(ApiErrorResponseWriter.class),
                                productionEnvironment);

                assertThat(productionController.isAuthRoutingDiagnosticsEnabled()).isFalse();
        }

        @Test
        void platformApexUsesPlatformOnlyAuthentication() {
                LoginRequest request = new LoginRequest("admin@example.test", "pw");
                MockHttpServletRequest servletRequest = request("hms.com");
                when(resolver.classify("hms.com")).thenReturn(new HostResolution(HostType.PLATFORM, "hms.com", null));
                when(authService.loginPlatform(eq(request), any(), any())).thenReturn(mock(AuthResponse.class));

                controller.login(request, servletRequest, null);

                verify(authService).loginPlatform(eq(request), any(), any());
                verify(authService, never()).login(eq(request), any(), any(), any());
                verify(authService, never()).loginHospitalV2(any(), any(), any(), any(), any());
        }

        @Test
        void recoveryOtpRequiresMatchingAuthenticatedHospitalSessionAndKeepsProofOutOfJson() {
                UUID userId = UUID.randomUUID();
                UUID organizationId = UUID.randomUUID();
                UUID sessionId = UUID.randomUUID();
                String host = "citycare.hms.com";
                when(resolver.requireKnownOrganizationForLogin(host)).thenReturn(organizationId);
                when(authorizationService.currentUser()).thenReturn(new AuthenticatedUser(
                                userId, organizationId, null, java.util.Set.of("HOSPITAL_OWNER"), java.util.Set.of(),
                                1, ProductCode.HMS, sessionId, "refresh-generation"));
                when(authService.verifyHospitalPasswordOtpForRecovery(
                                organizationId, "owner@example.test", "123456", userId, sessionId))
                                .thenReturn(new PasswordResetService.HospitalReauthResult(
                                                "reset-authorization",
                                                sessionId,
                                                new com.hms.modules.user.service.RefreshTokenService.RecoveryCredential(
                                                                "recovery-proof-secret",
                                                                java.time.Instant.now().plusSeconds(3600))));
                MockHttpServletRequest request = request(host);
                request.addHeader("X-HMS-Refresh-Session-Id", sessionId.toString());

                var response = controller.verifyResetOtp(
                                new VerifyResetOtpRequest("owner@example.test", "123456"), request, null);

                assertThat(response.getHeaders().getFirst("Set-Cookie"))
                                .contains("__Secure-hms-hospital-recovery-" + sessionId)
                                .contains("recovery-proof-secret")
                                .contains("HttpOnly")
                                .contains("Secure")
                                .contains("SameSite=Strict")
                                .contains("Path=/api/v1/auth/hospital/session-recovery-v2/"
                                                + sessionId + "/logout");
                assertThat(response.getBody().data().toString())
                                .contains("recoveryEnabled=true")
                                .doesNotContain("resetToken")
                                .doesNotContain("reset-authorization")
                                .doesNotContain("recovery-proof-secret");
                verify(authService).verifyHospitalPasswordOtpForRecovery(
                                organizationId, "owner@example.test", "123456", userId, sessionId);
        }

        @Test
        void recoveryEnrollmentRejectsMissingAuthenticationAndMismatchedSessionId() {
                UUID organizationId = UUID.randomUUID();
                UUID requestedSessionId = UUID.randomUUID();
                String host = "citycare.hms.com";
                when(resolver.requireKnownOrganizationForLogin(host)).thenReturn(organizationId);
                MockHttpServletRequest request = request(host);
                request.addHeader("X-HMS-Refresh-Session-Id", requestedSessionId.toString());
                doThrow(new UnauthorizedException("UNAUTHORIZED", "Authentication is required"))
                                .when(authorizationService).currentUser();

                assertThatThrownBy(() -> controller.verifyResetOtp(
                                new VerifyResetOtpRequest("owner@example.test", "123456"), request, null))
                                .isInstanceOf(UnauthorizedException.class);

                UUID anotherSessionId = UUID.randomUUID();
                doReturn(new AuthenticatedUser(
                                UUID.randomUUID(), organizationId, null, java.util.Set.of("HOSPITAL_OWNER"),
                                java.util.Set.of(), 1, ProductCode.HMS, anotherSessionId, "refresh-generation"))
                                .when(authorizationService).currentUser();
                assertThatThrownBy(() -> controller.verifyResetOtp(
                                new VerifyResetOtpRequest("owner@example.test", "123456"), request, null))
                                .isInstanceOf(UnauthorizedException.class);
                verify(authService, never()).verifyHospitalPasswordOtpForRecovery(
                                any(), any(), any(), any(), any());

                UUID superAdminSessionId = UUID.randomUUID();
                doReturn(new AuthenticatedUser(
                                UUID.randomUUID(), organizationId, null, java.util.Set.of("SUPER_ADMIN"),
                                java.util.Set.of(), 1, ProductCode.HMS, superAdminSessionId, "refresh-generation"))
                                .when(authorizationService).currentUser();
                MockHttpServletRequest superAdminRequest = request(host);
                superAdminRequest.addHeader("X-HMS-Refresh-Session-Id", superAdminSessionId.toString());
                assertThatThrownBy(() -> controller.verifyResetOtp(
                                new VerifyResetOtpRequest("owner@example.test", "123456"), superAdminRequest, null))
                                .isInstanceOf(UnauthorizedException.class);
                verify(authService, never()).verifyHospitalPasswordOtpForRecovery(
                                any(), any(), any(), any(), any());
        }

        @Test
        void passwordResetOtpWithoutSessionStillUsesThePublicResetFlow() {
                UUID organizationId = UUID.randomUUID();
                String host = "citycare.hms.com";
                when(resolver.requireKnownOrganizationForLogin(host)).thenReturn(organizationId);
                when(authService.verifyHospitalPasswordOtp(organizationId, "owner@example.test", "123456"))
                                .thenReturn("reset-authorization");

                var response = controller.verifyResetOtp(
                                new VerifyResetOtpRequest("owner@example.test", "123456"), request(host), null);

                assertThat(response.getHeaders().get("Set-Cookie")).isNull();
                assertThat(response.getBody().data().toString())
                                .contains("reset-authorization")
                                .doesNotContain("recovery");
                verify(authService).verifyHospitalPasswordOtp(organizationId, "owner@example.test", "123456");
                verify(authorizationService, never()).currentUser();
        }

        @Test
        void tenantV2LoginSetsSessionScopedCookiesAndReturnsSessionId() {
                UUID organizationId = UUID.randomUUID();
                UUID sessionId = UUID.randomUUID();
                String host = "gajanan-hospital.localhost";
                LoginRequest request = new LoginRequest("owner@example.test", "pw");
                MockHttpServletRequest servletRequest = request(host);
                servletRequest.addHeader("X-HMS-Refresh-Protocol", "session-v2");
                when(resolver.classify(host))
                                .thenReturn(new HostResolution(HostType.TENANT, host, organizationId));
                when(resolver.requireKnownOrganizationForLogin(host)).thenReturn(organizationId);
                when(authService.loginHospitalV2(eq(request), eq(organizationId), eq(host), any(), any()))
                                .thenReturn(authResponse(sessionId, "opaque-session-refresh-token"));

                var response = controller.login(request, servletRequest, null);

                assertThat(response.getHeaders().getFirst("X-HMS-Refresh-Session-Id"))
                                .isEqualTo(sessionId.toString());
                assertThat(response.getHeaders().get("Set-Cookie"))
                                .anySatisfy(cookie -> assertThat(cookie).contains("hms-hospital-refresh-" + sessionId))
                                .anySatisfy(cookie -> assertThat(cookie).contains("hms-hospital-csrf-" + sessionId))
                                .noneSatisfy(cookie -> assertThat(cookie).startsWith("hms-refresh-token="))
                                .noneSatisfy(cookie -> assertThat(cookie)
                                                .startsWith("hms-hospital-refresh-").contains("; Secure"))
                                .noneSatisfy(cookie -> assertThat(cookie)
                                                .startsWith("hms-hospital-csrf-").contains("; Secure"));
                verify(authService).loginHospitalV2(eq(request), eq(organizationId), eq(host), any(), any());
                verify(authService, never()).login(eq(request), any(), any(), any());
                verify(authService, never()).loginPlatform(any(), any(), any());
        }

        @Test
        void tenantV2LoginExpiresAllCookiesForRetiredSessionsAndHistoricalRecoveryPaths() {
                UUID organizationId = UUID.randomUUID();
                UUID sessionId = UUID.randomUUID();
                UUID retiredSessionId = UUID.randomUUID();
                String host = "gajanan-hospital.localhost";
                LoginRequest request = new LoginRequest("owner@example.test", "pw");
                MockHttpServletRequest servletRequest = request(host);
                servletRequest.addHeader("X-HMS-Refresh-Protocol", "session-v2");
                when(resolver.classify(host))
                                .thenReturn(new HostResolution(HostType.TENANT, host, organizationId));
                when(resolver.requireKnownOrganizationForLogin(host)).thenReturn(organizationId);
                when(authService.loginHospitalV2(eq(request), eq(organizationId), eq(host), any(), any()))
                                .thenReturn(authResponse(sessionId, "opaque-session-refresh-token",
                                                List.of(retiredSessionId)));

                var response = controller.login(request, servletRequest, null);
                var cookies = response.getHeaders().get("Set-Cookie");

                assertThat(cookies)
                                .anySatisfy(cookie -> assertThat(cookie)
                                                .contains("hms-hospital-refresh-" + retiredSessionId)
                                                .contains("Max-Age=0"))
                                .anySatisfy(cookie -> assertThat(cookie)
                                                .contains("hms-hospital-csrf-" + retiredSessionId)
                                                .contains("Max-Age=0"))
                                .anySatisfy(cookie -> assertThat(cookie)
                                                .contains("__Secure-hms-hospital-recovery-" + retiredSessionId)
                                                .contains("Max-Age=0")
                                                .contains("Path=/api/v1/auth/hospital/session-recovery-v2/"
                                                                + retiredSessionId + "/logout"))
                                .anySatisfy(cookie -> assertThat(cookie)
                                                .contains("__Secure-hms-hospital-recovery-" + retiredSessionId)
                                                .contains("Max-Age=0")
                                                .contains("Path=/api/v1/auth/hospital/session-recovery/;"))
                                .anySatisfy(cookie -> assertThat(cookie)
                                                .contains("__Secure-hms-hospital-recovery-" + retiredSessionId)
                                                .contains("Max-Age=0")
                                                .contains("Path=/api/v1/auth/hospital/session-recovery/logout"));
        }

        @Test
        void repeatedV2LoginReplacementDoesNotAccumulateSessionCookies() {
                UUID organizationId = UUID.randomUUID();
                String host = "gajanan-hospital.localhost";
                Map<String, String> cookieJar = new HashMap<>();
                UUID retiredSessionId = null;
                when(resolver.classify(host))
                                .thenReturn(new HostResolution(HostType.TENANT, host, organizationId));
                when(resolver.requireKnownOrganizationForLogin(host)).thenReturn(organizationId);

                for (int cycle = 0; cycle < 4; cycle++) {
                        UUID sessionId = UUID.randomUUID();
                        UUID previousSessionId = retiredSessionId;
                        LoginRequest request = new LoginRequest("owner" + cycle + "@example.test", "pw");
                        MockHttpServletRequest servletRequest = request(host);
                        servletRequest.addHeader("X-HMS-Refresh-Protocol", "session-v2");
                        List<UUID> retired = retiredSessionId == null ? List.of() : List.of(retiredSessionId);
                        when(authService.loginHospitalV2(
                                        eq(request), eq(organizationId), eq(host), any(), any()))
                                        .thenReturn(authResponse(sessionId, "refresh-" + cycle, retired));

                        var response = controller.login(request, servletRequest, null);
                        applyCookieHeaders(cookieJar, response.getHeaders().get("Set-Cookie"));
                        if (previousSessionId != null) {
                                assertThat(cookieJar.keySet())
                                                .noneMatch(key -> key.startsWith(
                                                                "__Secure-hms-hospital-recovery-"
                                                                                + previousSessionId + "|"));
                        }

                        String recoveryName = "__Secure-hms-hospital-recovery-" + sessionId;
                        cookieJar.put(recoveryName + "|/api/v1/auth/hospital/session-recovery-v2/"
                                        + sessionId + "/logout", recoveryName + "=proof");
                        cookieJar.put(recoveryName + "|/api/v1/auth/hospital/session-recovery/",
                                        recoveryName + "=legacy-proof");
                        cookieJar.put(recoveryName + "|/api/v1/auth/hospital/session-recovery/logout",
                                        recoveryName + "=older-proof");
                        assertThat(cookieJar).hasSize(5);
                        retiredSessionId = sessionId;
                }
        }

        private static void applyCookieHeaders(Map<String, String> jar, List<String> cookies) {
                for (String cookie : cookies) {
                        int valueEnd = cookie.indexOf(';');
                        String nameValue = valueEnd < 0 ? cookie : cookie.substring(0, valueEnd);
                        String name = nameValue.substring(0, nameValue.indexOf('='));
                        String path = java.util.Arrays.stream(cookie.split(";"))
                                        .map(attribute -> attribute.trim())
                                        .filter(attribute -> attribute.startsWith("Path="))
                                        .map(attribute -> attribute.substring("Path=".length()))
                                        .findFirst().orElse("/");
                        String key = name + "|" + path;
                        if (cookie.contains("Max-Age=0")) jar.remove(key);
                        else jar.put(key, nameValue);
                }
        }

        @Test
        void platformLoginIgnoresSessionV2HeaderAndKeepsLegacyCookies() {
                UUID sessionId = UUID.randomUUID();
                LoginRequest request = new LoginRequest("admin@example.test", "pw");
                MockHttpServletRequest servletRequest = request("localhost");
                servletRequest.addHeader("X-HMS-Refresh-Protocol", "session-v2");
                when(resolver.classify("localhost"))
                                .thenReturn(new HostResolution(HostType.PLATFORM, "localhost", null));
                when(authService.loginPlatform(eq(request), any(), any()))
                                .thenReturn(authResponse(sessionId, "platform-refresh-token"));

                var response = controller.login(request, servletRequest, null);

                assertThat(response.getHeaders().getFirst("X-HMS-Refresh-Session-Id")).isNull();
                assertThat(response.getHeaders().get("Set-Cookie"))
                                .anySatisfy(cookie -> assertThat(cookie).contains("hms-refresh-token"))
                                .anySatisfy(cookie -> assertThat(cookie).contains("hms-csrf-token"))
                                .noneSatisfy(cookie -> assertThat(cookie).contains("hms-hospital-refresh-"))
                                .noneSatisfy(cookie -> assertThat(cookie).contains("; Secure"));
                verify(authService, never()).loginHospitalV2(any(), any(), any(), any(), any());
        }

        @Test
        void configuredSecureFlagAppliesToHospitalAndPlatformLoginAndRefreshCookies() {
                AuthController secureController = controllerWithCookieSecure(true);
                UUID sessionId = UUID.randomUUID();
                UUID organizationId = UUID.randomUUID();
                String tenantHost = "gajanan-hospital.localhost";
                LoginRequest hospitalLogin = new LoginRequest("owner@example.test", "pw");
                when(resolver.classify(tenantHost))
                                .thenReturn(new HostResolution(HostType.TENANT, tenantHost, organizationId));
                when(resolver.requireKnownOrganizationForLogin(tenantHost)).thenReturn(organizationId);
                when(authService.loginHospitalV2(
                                eq(hospitalLogin), eq(organizationId), eq(tenantHost), any(), any()))
                                .thenReturn(authResponse(sessionId, "tenant-refresh-token"));
                MockHttpServletRequest hospitalRequest = request(tenantHost);
                hospitalRequest.addHeader("X-HMS-Refresh-Protocol", "session-v2");

                var hospitalResponse = secureController.login(hospitalLogin, hospitalRequest, null);
                var hospitalCookies = hospitalResponse.getHeaders().get("Set-Cookie");
                assertCookie(hospitalCookies, "hms-hospital-refresh-" + sessionId, true, true, "2592000");
                assertCookie(hospitalCookies, "hms-hospital-csrf-" + sessionId, true, false, "2592000");

                LoginRequest platformLogin = new LoginRequest("admin@example.test", "pw");
                when(resolver.classify("localhost"))
                                .thenReturn(new HostResolution(HostType.PLATFORM, "localhost", null));
                when(authService.loginPlatform(eq(platformLogin), any(), any()))
                                .thenReturn(authResponse(sessionId, "platform-refresh-token"));
                var platformResponse = secureController.login(platformLogin, request("localhost"), null);
                var platformCookies = platformResponse.getHeaders().get("Set-Cookie");
                assertCookie(platformCookies, "hms-refresh-token", true, true, "2592000");
                assertCookie(platformCookies, "hms-csrf-token", true, false, "2592000");

                var refreshRequest = new com.hms.modules.auth.dto.request.RefreshRequest("platform-refresh-token");
                when(authService.refresh(refreshRequest, "localhost"))
                                .thenReturn(authResponse(sessionId, "rotated-platform-refresh-token"));
                var refreshResponse = secureController.refresh(refreshRequest, request("localhost"), null);
                var refreshCookies = refreshResponse.getHeaders().get("Set-Cookie");
                assertCookie(refreshCookies, "hms-refresh-token", true, true, "2592000");
                assertCookie(refreshCookies, "hms-csrf-token", true, false, "2592000");
        }

        @Test
        void untrustedForwardedHostCannotSelectAnotherTenantForLogin() {
                LoginRequest request = new LoginRequest("admin@example.test", "pw");
                MockHttpServletRequest servletRequest = request("localhost");
                servletRequest.addHeader("X-Forwarded-Host", "gajanan-hospital.localhost");
                when(resolver.classify("localhost"))
                                .thenReturn(new HostResolution(HostType.PLATFORM, "localhost", null));
                when(authService.loginPlatform(eq(request), any(), any()))
                                .thenReturn(authResponse(UUID.randomUUID(), "platform-refresh-token"));

                controller.login(request, servletRequest, null);

                verify(authService).loginPlatform(eq(request), any(), any());
                verify(authService, never()).login(any(), any(), any(), any());
                verify(resolver, never()).classify("gajanan-hospital.localhost");
        }

        @Test
        void tenantHostUsesResolvedOrganization() {
                var organizationId = java.util.UUID.randomUUID();
                LoginRequest request = new LoginRequest("owner@example.test", "pw");
                MockHttpServletRequest servletRequest = request("citycare.hms.com");
                when(resolver.classify("citycare.hms.com"))
                                .thenReturn(new HostResolution(HostType.TENANT, "citycare.hms.com", organizationId));
                when(resolver.requireKnownOrganizationForLogin("citycare.hms.com")).thenReturn(organizationId);
                when(authService.login(eq(request), eq(organizationId), any(), any()))
                                .thenReturn(mock(AuthResponse.class));

                controller.login(request, servletRequest, null);

                verify(authService).login(eq(request), eq(organizationId), any(), any());
                verify(authService, never()).loginHospitalV2(any(), any(), any(), any(), any());
                verify(authService, never()).loginPlatform(any(), any(), any());
        }

        @Test
        void unsupportedTenantProtocolHeaderUsesLegacyLogin() {
                var organizationId = java.util.UUID.randomUUID();
                LoginRequest request = new LoginRequest("owner@example.test", "pw");
                MockHttpServletRequest servletRequest = request("citycare.hms.com");
                servletRequest.addHeader("X-HMS-Refresh-Protocol", "session-v3");
                when(resolver.classify("citycare.hms.com"))
                                .thenReturn(new HostResolution(HostType.TENANT, "citycare.hms.com", organizationId));
                when(resolver.requireKnownOrganizationForLogin("citycare.hms.com")).thenReturn(organizationId);
                when(authService.login(eq(request), eq(organizationId), any(), any()))
                                .thenReturn(mock(AuthResponse.class));

                controller.login(request, servletRequest, null);

                verify(authService).login(eq(request), eq(organizationId), any(), any());
                verify(authService, never()).loginHospitalV2(any(), any(), any(), any(), any());
        }

        @Test
        void unknownHostCannotFallThroughToPlatformLogin() {
                LoginRequest request = new LoginRequest("owner@example.test", "pw");
                MockHttpServletRequest servletRequest = request("unknown.hms.com");
                when(resolver.classify("unknown.hms.com"))
                                .thenReturn(new HostResolution(HostType.UNKNOWN, "unknown.hms.com", null));
                when(resolver.requireKnownOrganizationForLogin("unknown.hms.com")).thenReturn(null);

                assertThatThrownBy(() -> controller.login(request, servletRequest, null))
                                .isInstanceOf(UnauthorizedException.class);
                verifyNoInteractions(authService);
        }

        @Test
        void refreshPassesRequestHostnameWithoutRequiringAnAccessBearerToken() {
                var request = new com.hms.modules.auth.dto.request.RefreshRequest("opaque-refresh-token");
                MockHttpServletRequest servletRequest = request("citycare.hms.com");
                when(resolver.classify("citycare.hms.com"))
                                .thenReturn(new HostResolution(HostType.TENANT, "citycare.hms.com", UUID.randomUUID()));
                when(authService.refresh(request, "citycare.hms.com")).thenReturn(mock(AuthResponse.class));

                controller.refresh(request, servletRequest, null);

                verify(authService).refresh(request, "citycare.hms.com");
                org.assertj.core.api.Assertions.assertThat(servletRequest.getHeader("Authorization")).isNull();
        }

        @Test
        void refreshHttpEndpointPassesHostWithoutBearerAuthorization() throws Exception {
                var request = new com.hms.modules.auth.dto.request.RefreshRequest("opaque-refresh-token");
                when(resolver.classify("citycare.hms.com"))
                                .thenReturn(new HostResolution(HostType.TENANT, "citycare.hms.com", UUID.randomUUID()));
                when(authService.refresh(request, "citycare.hms.com")).thenReturn(mock(AuthResponse.class));

                mockMvc.perform(post("/api/v1/auth/refresh")
                                .header("Host", "citycare.hms.com")
                                .contentType("application/json")
                                .content("{\"refreshToken\":\"opaque-refresh-token\"}"))
                                .andExpect(status().isOk());

                verify(authService).refresh(request, "citycare.hms.com");
        }

        @Test
        void hospitalV2RefreshUsesTheSelectedSessionCookieAndReturnsOnlyThatCookie() {
                UUID sessionId = UUID.randomUUID();
                String refreshToken = "opaque-session-refresh-token";
                String csrfToken = "session-csrf-token";
                String host = "citycare.hms.com";
                when(resolver.classify(host)).thenReturn(new HostResolution(HostType.TENANT, host, UUID.randomUUID()));
                MockHttpServletRequest request = request(host);
                request.addHeader("X-HMS-Refresh-Protocol", "session-v2");
                request.addHeader("X-HMS-Refresh-Session-Id", sessionId.toString());
                request.addHeader("X-CSRF-Token", csrfToken);
                request.setCookies(
                                new Cookie("hms-hospital-refresh-" + sessionId, refreshToken),
                                new Cookie("hms-hospital-csrf-" + sessionId, csrfToken));

                UUID revokedSessionId = UUID.randomUUID();
                when(authService.refreshHospital(
                                new com.hms.modules.auth.dto.request.RefreshRequest(refreshToken), host, sessionId))
                                .thenReturn(authResponse(sessionId, refreshToken, List.of(revokedSessionId)));
                var response = controllerWithCookieSecure(true).refresh(null, request, null);
                assertThat(response.getHeaders().getFirst("X-HMS-Refresh-Session-Id")).isEqualTo(sessionId.toString());
                var cookies = response.getHeaders().get("Set-Cookie");
                assertCookie(cookies, "hms-hospital-refresh-" + sessionId, true, true, "2592000");
                assertCookie(cookies, "hms-hospital-csrf-" + sessionId, true, false, "2592000");
                assertCookie(cookies, "hms-hospital-refresh-" + revokedSessionId, true, true, "0");
                assertCookie(cookies, "hms-hospital-csrf-" + revokedSessionId, true, false, "0");
                assertThat(cookies)
                                .anySatisfy(cookie -> assertThat(cookie)
                                                .contains("__Secure-hms-hospital-recovery-" + revokedSessionId)
                                                .contains("Max-Age=0")
                                                .contains("Path=/api/v1/auth/hospital/session-recovery/;"))
                                .anySatisfy(cookie -> assertThat(cookie)
                                                .contains("__Secure-hms-hospital-recovery-" + revokedSessionId)
                                                .contains("Max-Age=0")
                                                .contains("Path=/api/v1/auth/hospital/session-recovery/logout"));
                assertThat(response.getBody().data().refreshToken()).isNull();
                verify(authService).refreshHospital(
                                new com.hms.modules.auth.dto.request.RefreshRequest(refreshToken), host, sessionId);
        }

        @Test
        void hospitalV2RefreshSweepsHistoricalRecoveryPathsForActiveSession() {
                UUID sessionId = UUID.randomUUID();
                String host = "citycare.hms.com";
                String csrfToken = "session-csrf-token";
                when(resolver.classify(host)).thenReturn(new HostResolution(HostType.TENANT, host, UUID.randomUUID()));
                MockHttpServletRequest request = request(host);
                request.addHeader("X-HMS-Refresh-Protocol", "session-v2");
                request.addHeader("X-HMS-Refresh-Session-Id", sessionId.toString());
                request.addHeader("X-CSRF-Token", csrfToken);
                request.setCookies(
                                new Cookie("hms-hospital-refresh-" + sessionId, "opaque-refresh-token"),
                                new Cookie("hms-hospital-csrf-" + sessionId, csrfToken));
                when(authService.refreshHospital(any(), eq(host), eq(sessionId)))
                                .thenReturn(authResponse(sessionId, "rotated-refresh-token"));

                var response = controllerWithCookieSecure(true).refresh(null, request, null);
                var cookies = response.getHeaders().get("Set-Cookie");

                assertThat(cookies)
                                .anySatisfy(cookie -> assertThat(cookie)
                                                .contains("__Secure-hms-hospital-recovery-" + sessionId)
                                                .contains("Max-Age=0")
                                                .contains("Path=/api/v1/auth/hospital/session-recovery/;"))
                                .anySatisfy(cookie -> assertThat(cookie)
                                                .contains("__Secure-hms-hospital-recovery-" + sessionId)
                                                .contains("Max-Age=0")
                                                .contains("Path=/api/v1/auth/hospital/session-recovery/logout"))
                                .noneSatisfy(cookie -> assertThat(cookie)
                                                .contains("__Secure-hms-hospital-recovery-" + sessionId)
                                                .contains("Path=/api/v1/auth/hospital/session-recovery-v2/"
                                                                + sessionId + "/logout")
                                                .contains("Max-Age=0"));
        }

        @Test
        void hospitalV2LogoutExpiresOnlyTheSelectedSessionCookies() {
                UUID sessionId = UUID.randomUUID();
                String host = "citycare.hms.com";
                when(resolver.classify(host)).thenReturn(new HostResolution(HostType.TENANT, host, UUID.randomUUID()));
                when(authorizationService.currentUserOptional()).thenReturn(java.util.Optional.empty());
                MockHttpServletRequest request = request(host);
                request.addHeader("X-HMS-Refresh-Protocol", "session-v2");
                request.addHeader("X-HMS-Refresh-Session-Id", sessionId.toString());
                request.addHeader("X-CSRF-Token", "session-csrf-token");
                request.setCookies(
                                new Cookie("hms-hospital-refresh-" + sessionId, "session-refresh-token"),
                                new Cookie("hms-hospital-csrf-" + sessionId, "session-csrf-token"));

                var response = controllerWithCookieSecure(true).logout(null, request, null);

                verify(authService).logoutHospitalSession(null, sessionId, "session-refresh-token", host);
                var cookies = response.getHeaders().get("Set-Cookie");
                assertCookie(cookies, "hms-hospital-refresh-" + sessionId, true, true, "0");
                assertCookie(cookies, "hms-hospital-csrf-" + sessionId, true, false, "0");
        }

        @Test
        void hospitalV2LogoutDoesNotCallServiceForMissingRefreshCookieOrInvalidCsrf() {
                UUID sessionId = UUID.randomUUID();
                String host = "citycare.hms.com";
                when(resolver.classify(host)).thenReturn(new HostResolution(HostType.TENANT, host, UUID.randomUUID()));
                MockHttpServletRequest request = request(host);
                request.addHeader("X-HMS-Refresh-Protocol", "session-v2");
                request.addHeader("X-HMS-Refresh-Session-Id", sessionId.toString());

                assertThatThrownBy(() -> controller.logout(null, request, null))
                                .isInstanceOf(UnauthorizedException.class);
                request.setCookies(new Cookie("hms-hospital-refresh-" + sessionId, "refresh-cookie"));
                request.addHeader("X-CSRF-Token", "wrong-csrf");
                request.setCookies(new Cookie("hms-hospital-refresh-" + sessionId, "refresh-cookie"),
                                new Cookie("hms-hospital-csrf-" + sessionId, "expected-csrf"));
                assertThatThrownBy(() -> controller.logout(null, request, null))
                                .isInstanceOf(UnauthorizedException.class);

                verify(authService, never()).logoutHospitalSession(any(), any(), any(), any());
        }

        @Test
        void legacyHospitalLogoutStillAcceptsSharedCookieCompatibility() {
                UUID organizationId = UUID.randomUUID();
                String host = "citycare.hms.com";
                when(resolver.classify(host)).thenReturn(new HostResolution(HostType.TENANT, host, organizationId));
                MockHttpServletRequest request = request(host);
                request.addHeader("X-CSRF-Token", "legacy-csrf-token");
                request.setCookies(new Cookie("hms-refresh-token", "legacy-refresh-token"),
                                new Cookie("hms-csrf-token", "legacy-csrf-token"));

                var response = controller.logout(null, request, null);

                assertThat(response.getStatusCode().value()).isEqualTo(200);
                verify(authService).logout(null,
                                new com.hms.modules.auth.dto.request.LogoutRequest("legacy-refresh-token"), host);
                verify(authService, never()).logoutHospitalSession(any(), any(), any(), any());
        }

        @Test
        void platformLogoutExpiresLegacyCookiesWithConfiguredSecureFlag() {
                when(resolver.classify("localhost"))
                                .thenReturn(new HostResolution(HostType.PLATFORM, "localhost", null));
                when(authorizationService.currentUserOptional()).thenReturn(java.util.Optional.empty());

                var response = controllerWithCookieSecure(true).logout(null, request("localhost"), null);

                verify(authService).logout(null, new com.hms.modules.auth.dto.request.LogoutRequest(null), "localhost");
                var cookies = response.getHeaders().get("Set-Cookie");
                assertCookie(cookies, "hms-refresh-token", true, true, "0");
                assertCookie(cookies, "hms-csrf-token", true, false, "0");
        }

        @Test
        void rejectedPlatformLogoutStillExpiresLegacyCookiesSecurely() {
                when(resolver.classify("localhost"))
                                .thenReturn(new HostResolution(HostType.PLATFORM, "localhost", null));
                when(authorizationService.currentUserOptional()).thenReturn(java.util.Optional.empty());

                var response = controllerWithCookieSecure(true).logout(
                                new com.hms.modules.auth.dto.request.LogoutRequest("refresh-token"),
                                request("localhost"), null);

                assertThat(response.getStatusCode().value()).isEqualTo(401);
                var cookies = response.getHeaders().get("Set-Cookie");
                assertCookie(cookies, "hms-refresh-token", true, true, "0");
                assertCookie(cookies, "hms-csrf-token", true, false, "0");
        }

        @Test
        void hospitalSessionRevocationExpiresOnlyTheSelectedSessionCookies() {
                UUID userId = UUID.randomUUID();
                UUID sessionId = UUID.randomUUID();
                String host = "citycare.hms.com";
                when(resolver.classify(host)).thenReturn(new HostResolution(HostType.TENANT, host, UUID.randomUUID()));
                when(authorizationService.currentUserId()).thenReturn(userId);

                var response = controllerWithCookieSecure(true).revokeSession(sessionId, request(host), null);

                verify(authService).revokeSession(userId, sessionId);
                var cookies = response.getHeaders().get("Set-Cookie");
                assertCookie(cookies, "hms-hospital-refresh-" + sessionId, true, true, "0");
                assertCookie(cookies, "hms-hospital-csrf-" + sessionId, true, false, "0");
        }

        @Test
        void platformSessionRevocationDoesNotChangePlatformCookies() {
                UUID userId = UUID.randomUUID();
                UUID sessionId = UUID.randomUUID();
                when(resolver.classify("hms.com")).thenReturn(new HostResolution(HostType.PLATFORM, "hms.com", null));
                when(authorizationService.currentUserId()).thenReturn(userId);

                var response = controller.revokeSession(sessionId, request("hms.com"), null);

                verify(authService).revokeSession(userId, sessionId);
                assertThat(response.getHeaders().get("Set-Cookie")).isNull();
        }

        private AuthController controllerWithCookieSecure(boolean secure) {
                MockEnvironment environment = new MockEnvironment();
                environment.setProperty("hms.security.auth-cookie-secure", Boolean.toString(secure));
                return new AuthController(authService,
                                mock(com.hms.modules.auth.service.HospitalSessionRecoveryService.class),
                                authorizationService, resolver, mock(LoginAuditLogRepository.class),
                                mock(UserRepository.class), mock(IpLocationService.class),
                                mock(ApiErrorResponseWriter.class), environment);
        }

        private static void assertCookie(List<String> cookies, String name, boolean secure,
                        boolean httpOnly, String maxAge) {
                String cookie = cookies.stream()
                                .filter(value -> value.startsWith(name + "="))
                                .findFirst()
                                .orElseThrow(() -> new AssertionError("Missing cookie " + name));
                assertThat(cookie).contains("Path=/", "SameSite=Lax", "Max-Age=" + maxAge).doesNotContain("Domain=");
                if (secure)
                        assertThat(cookie).contains("; Secure");
                else
                        assertThat(cookie).doesNotContain("; Secure");
                if (httpOnly)
                        assertThat(cookie).contains("HttpOnly");
                else
                        assertThat(cookie).doesNotContain("HttpOnly");
        }

        private static AuthResponse authResponse(UUID sessionId, String refreshToken) {
                return authResponse(sessionId, refreshToken, List.of());
        }

        private static AuthResponse authResponse(UUID sessionId, String refreshToken, List<UUID> revokedSessionIds) {
                return new AuthResponse("access-token", refreshToken, "Bearer", 900,
                                new AuthUserSummary(UUID.randomUUID(), "doctor@example.test", "Test", "Doctor",
                                                UUID.randomUUID()),
                                null, List.of(), List.of("DOCTOR"), List.of(), List.of(), sessionId, revokedSessionIds,
                                null, null);
        }

        private static MockHttpServletRequest request(String host) {
                MockHttpServletRequest request = new MockHttpServletRequest();
                request.setServerName(host);
                return request;
        }
}
