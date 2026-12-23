package com.hms.modules.auth;

import com.hms.testing.PostgresTestDatabase;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.MockMvc;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.hms.modules.auth.dto.request.LoginRequest;
import com.hms.modules.auth.dto.request.LogoutRequest;
import com.hms.modules.auth.dto.request.RefreshRequest;
import com.hms.modules.auth.dto.response.AuthResponse;
import com.hms.modules.auth.service.AuthService;
import com.hms.modules.auth.service.TenantHostResolver;
import com.hms.common.exception.LoginRateLimitedException;
import com.hms.common.exception.UnauthorizedException;
import com.hms.security.JwtAccessTokenClaims;
import com.hms.security.JwtAccessTokenService;

@SpringBootTest(properties = { "spring.jpa.hibernate.ddl-auto=none", "logging.level.root=WARN",
                "hms.tenant.base-domain=localhost", "hms.rate-limit.enabled=false" })
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@EnabledIf("databaseAvailable")
class AuthenticationIntegrationTests {
        static boolean databaseAvailable() {
                return PostgresTestDatabase.available();
        }

        @DynamicPropertySource
        static void database(DynamicPropertyRegistry properties) {
                PostgresTestDatabase.configure(properties);
        }

        @Autowired
        JdbcTemplate jdbc;
        @Autowired
        MockMvc mvc;
        @Autowired
        ObjectMapper mapper;
        @Autowired
        PasswordEncoder encoder;
        @Autowired
        AuthService auth;
        @Autowired
        JwtAccessTokenService tokens;
        @Autowired
        TenantHostResolver tenantHostResolver;
        @Autowired
        Environment environment;
        private static final String PASSWORD = "Regression-only-password-42";

        @Test
        void emailChangeVerificationRouteIsPublicAndRejectsUnknownTokens() throws Exception {
                mvc.perform(post("/api/v1/auth/email-change/verify")
                                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                                .content(mapper.writeValueAsString(Map.of("token",
                                        "Abcd1234-efgh5678_ijkl9012mnop3456"))))
                        .andExpect(status().isNotFound())
                        .andExpect(jsonPath("$.error.code").value("EMAIL_CHANGE_TOKEN_INVALID"));
        }

        @Test
        void loginUsesHashedCredentialsAndRefreshTokensAndCurrentPermissions() throws Exception {
                Fixture f = fixture();
                AuthResponse response = auth.login(new LoginRequest(f.email(), PASSWORD));
                assertThat(response.permissions()).contains("OPD_VIEW");
                assertThat(jdbc.queryForObject("SELECT token_hash FROM refresh_tokens WHERE user_id = ?", String.class,
                                f.user()))
                                .hasSize(64).isNotEqualTo(response.refreshToken());
                assertThat(jdbc.queryForObject("SELECT password_hash FROM user_credentials WHERE user_id = ?",
                                String.class, f.user()))
                                .isNotEqualTo(PASSWORD);
                mvc.perform(get("/api/v1/me").header("Host", host(f))
                                .header("Authorization", "Bearer " + response.accessToken()))
                                .andExpect(status().isOk()).andExpect(jsonPath("data.id").value(f.user().toString()));
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM login_audit_logs WHERE user_id = ? AND success = true",
                                Integer.class, f.user()))
                                .isEqualTo(1);
        }

        @Test
        void confirmedTenantV2LoginPersistsProtocolAndLegacyLoginRemainsLegacy() throws Exception {
                Fixture f = fixture();
                AuthResponse legacy = auth.login(new LoginRequest(f.email(), PASSWORD));
                assertThat(jdbc.queryForObject(
                                "SELECT session_protocol FROM refresh_tokens WHERE id = ?", String.class,
                                legacy.sessionId()))
                                .isEqualTo("LEGACY");

                MvcResult v2Login = mvc.perform(post("/api/v1/auth/login")
                                .header("Host", host(f))
                                .header("X-HMS-Refresh-Protocol", "session-v2")
                                .contentType("application/json")
                                .content(mapper.writeValueAsString(Map.of("email", f.email(), "password", PASSWORD))))
                                .andExpect(status().isOk())
                                .andReturn();
                UUID v2SessionId = UUID.fromString(v2Login.getResponse().getHeader("X-HMS-Refresh-Session-Id"));

                assertThat(jdbc.queryForObject(
                                "SELECT session_protocol FROM refresh_tokens WHERE id = ?", String.class, v2SessionId))
                                .isEqualTo("HOSPITAL_V2");
        }

        @Test
        void legacySessionMigrationDoesNotPromoteItsPersistedProtocol() throws Exception {
                Fixture f = fixture();
                AuthResponse legacy = auth.login(new LoginRequest(f.email(), PASSWORD));
                Cookie legacyRefresh = new Cookie("hms-refresh-token", legacy.refreshToken());
                Cookie legacyCsrf = new Cookie("hms-csrf-token", "migration-csrf");

                MvcResult migrated = mvc.perform(post("/api/v1/auth/refresh")
                                .header("Host", host(f))
                                .header("X-HMS-Refresh-Protocol", "session-v2")
                                .header("X-HMS-Refresh-Migration", "true")
                                .header("X-HMS-Refresh-Session-Id", legacy.sessionId().toString())
                                .header("X-CSRF-Token", "migration-csrf")
                                .cookie(legacyRefresh, legacyCsrf))
                                .andExpect(status().isOk())
                                .andReturn();

                UUID migratedSessionId = UUID.fromString(
                                migrated.getResponse().getHeader("X-HMS-Refresh-Session-Id"));
                assertThat(migratedSessionId).isEqualTo(legacy.sessionId());
                assertThat(jdbc.queryForObject(
                                "SELECT session_protocol FROM refresh_tokens WHERE id = ?", String.class,
                                migratedSessionId))
                                .isEqualTo("LEGACY");
        }

        @Test
        void v182DefaultsOmittedProtocolToLegacyAndConstrainsRecoveryMetadata() throws Exception {
                Fixture f = fixture();
                UUID legacySessionId = UUID.randomUUID();
                String legacyTokenHash = sha256Hex(UUID.randomUUID().toString());
                jdbc.update("""
                                INSERT INTO refresh_tokens (id, user_id, token_version, token_hash, expires_at, created_at)
                                VALUES (?, ?, 0, ?, now() + INTERVAL '1 day', now())
                                """,
                                legacySessionId, f.user(), legacyTokenHash);
                assertThat(jdbc.queryForObject(
                                "SELECT session_protocol FROM refresh_tokens WHERE id = ?", String.class,
                                legacySessionId))
                                .isEqualTo("LEGACY");

                Instant issuedAt = Instant.now().minusSeconds(1);
                String recoveryHash = sha256Hex(UUID.randomUUID().toString());
                Throwable recoveryUpdateFailure = catchThrowable(() -> jdbc.update(
                                "UPDATE refresh_tokens SET recovery_secret_hash = ?, recovery_issued_at = ?, recovery_expires_at = ? WHERE id = ?",
                                recoveryHash, java.sql.Timestamp.from(issuedAt),
                                java.sql.Timestamp.from(issuedAt.plusSeconds(600)), legacySessionId));
                assertThat(recoveryUpdateFailure)
                                .withFailMessage("Expected a V182 constraint failure, got %s",
                                        recoveryUpdateFailure == null ? "no exception" : recoveryUpdateFailure.getCause())
                                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
                assertThatThrownBy(() -> jdbc.update(
                                "UPDATE refresh_tokens SET session_protocol = 'UNSUPPORTED' WHERE id = ?",
                                legacySessionId))
                                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);

                AuthResponse v2 = auth.loginHospitalV2(
                                new LoginRequest(f.email(), PASSWORD), f.organization(), host(f), null, null);
                jdbc.update(
                                "UPDATE refresh_tokens SET recovery_secret_hash = ?, recovery_issued_at = ?, recovery_expires_at = ? WHERE id = ?",
                                recoveryHash, java.sql.Timestamp.from(issuedAt),
                                java.sql.Timestamp.from(issuedAt.plusSeconds(600)), v2.sessionId());
                assertThat(jdbc.queryForObject(
                                "SELECT recovery_secret_hash FROM refresh_tokens WHERE id = ?", String.class,
                                v2.sessionId()))
                                .isEqualTo(recoveryHash);
        }

        @Test
        void disabledRoleLosesItsPermissionsImmediatelyEvenWithExistingJwt() throws Exception {
                Fixture f = fixture();
                AuthResponse response = auth.login(new LoginRequest(f.email(), PASSWORD));
                jdbc.update("UPDATE roles SET status = 'INACTIVE' WHERE id = ?", f.role());
                mvc.perform(get("/api/v1/me/permissions").header("Host", host(f))
                                .header("Authorization", "Bearer " + response.accessToken()))
                                .andExpect(status().isOk()).andExpect(jsonPath("data").isEmpty());
                mvc.perform(post("/api/v1/clinical-notes/{id}/finalize", UUID.randomUUID()).header("Host", host(f))
                                .header("Authorization", "Bearer " + response.accessToken()))
                                .andExpect(status().isForbidden());
        }

        @Test
        void disabledUserAndRevokedBranchCannotUseExistingJwt() throws Exception {
                Fixture f = fixture();
                String token = auth.login(new LoginRequest(f.email(), PASSWORD)).accessToken();
                jdbc.update("UPDATE user_branches SET status = 'INACTIVE' WHERE user_id = ?", f.user());
                mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + token))
                                .andExpect(status().isUnauthorized())
                                .andExpect(jsonPath("error.code").value("UNAUTHORIZED"));
                jdbc.update("UPDATE user_branches SET status = 'ACTIVE' WHERE user_id = ?", f.user());
                jdbc.update("UPDATE users SET status = 'INACTIVE' WHERE id = ?", f.user());
                mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + token))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        void signedButMalformedOrCrossTenantClaimsAreRejected() throws Exception {
                Fixture f = fixture();
                for (String organization : List.of(UUID.randomUUID().toString(), "not-a-uuid")) {
                        String token = tokens.createAccessToken(
                                        new JwtAccessTokenClaims(f.user().toString(), f.user().toString(),
                                                        organization, f.branch().toString(), List.of("SUPER_ADMIN"),
                                                        List.of("ROLE_ASSIGN"), 0));
                        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + token))
                                        .andExpect(status().isUnauthorized());
                }
        }

        @Test
        void passwordChangeRevokesAccessAndRefreshTokens() throws Exception {
                Fixture f = fixture();
                AuthResponse response = auth.login(new LoginRequest(f.email(), PASSWORD));
                mvc.perform(post("/api/v1/auth/change-password").header("Host", host(f))
                                .header("Authorization", "Bearer " + response.accessToken())
                                .contentType("application/json").content(mapper.writeValueAsString(Map.of(
                                                "currentPassword", PASSWORD, "newPassword",
                                                "Changed-regression-password-42"))))
                                .andExpect(status().isOk());
                mvc.perform(get("/api/v1/me").header("Host", host(f))
                                .header("Authorization", "Bearer " + response.accessToken()))
                                .andExpect(status().isUnauthorized());
                assertThatThrownBy(() -> auth.refresh(new RefreshRequest(response.refreshToken()), host(f)))
                                .isInstanceOf(UnauthorizedException.class);
                assertThat(auth.login(new LoginRequest(f.email(), "Changed-regression-password-42")).accessToken())
                                .isNotBlank();
        }

        @Test
        void failedLoginCountersPersistAndLockoutApplies() {
                Fixture f = fixture();
                for (int attempt = 0; attempt < 4; attempt++) {
                        assertThatThrownBy(() -> auth.login(new LoginRequest(f.email(), "incorrect")))
                                        .isInstanceOf(UnauthorizedException.class);
                }
                assertThatThrownBy(() -> auth.login(new LoginRequest(f.email(), "incorrect")))
                                .isInstanceOf(LoginRateLimitedException.class);
                assertThat(jdbc.queryForObject("SELECT locked_until > now() FROM user_credentials WHERE user_id = ?",
                                Boolean.class, f.user())).isTrue();
                assertThatThrownBy(() -> auth.login(new LoginRequest(f.email(), PASSWORD)))
                                .isInstanceOf(LoginRateLimitedException.class);
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM login_audit_logs WHERE user_id = ? AND success = false",
                                Integer.class, f.user())).isEqualTo(6);
        }

        @Test
        void inactiveOrganizationCannotLoginOrCreateRefreshTokens() throws Exception {
                Fixture f = fixture();
                jdbc.update("UPDATE organizations SET status = 'INACTIVE' WHERE id = ?", f.organization());
                mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                                .content(mapper.writeValueAsString(Map.of("email", f.email(), "password", PASSWORD))))
                                .andExpect(status().isUnauthorized());
                assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE user_id = ?", Integer.class,
                                f.user())).isZero();
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM login_audit_logs WHERE user_id = ? AND success = true",
                                Integer.class, f.user())).isZero();
        }

        @Test
        void simultaneousRefreshCreatesOnlyOneSuccessor() throws Exception {
                Fixture f = fixture();
                String refresh = auth.login(new LoginRequest(f.email(), PASSWORD)).refreshToken();
                CountDownLatch start = new CountDownLatch(1);
                Callable<RefreshAttempt> rotate = () -> {
                        start.await(10, TimeUnit.SECONDS);
                        try {
                                auth.refresh(new RefreshRequest(refresh), host(f));
                                return new RefreshAttempt(true, null);
                        } catch (UnauthorizedException rejected) {
                                return new RefreshAttempt(false, rejected.getCode());
                        }
                };
                try (var pool = Executors.newFixedThreadPool(2)) {
                        var first = pool.submit(rotate);
                        var second = pool.submit(rotate);
                        start.countDown();
                        List<RefreshAttempt> attempts = List.of(first.get(20, TimeUnit.SECONDS),
                                        second.get(20, TimeUnit.SECONDS));
                        assertThat(attempts).filteredOn(attempt -> attempt.succeeded()).hasSize(1);
                        assertThat(attempts).filteredOn(attempt -> !attempt.succeeded()).hasSize(1);
                        assertThat(attempts.stream().filter(attempt -> !attempt.succeeded()).findFirst().orElseThrow()
                                        .errorCode())
                                        .isEqualTo("AUTH_REFRESH_TOKEN_INVALID");
                }
                assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE user_id = ?", Integer.class,
                                f.user())).isEqualTo(2);
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM refresh_tokens WHERE user_id = ? AND revoked_at IS NULL",
                                Integer.class, f.user())).isEqualTo(1);
        }

        @Test
        void simultaneousHospitalV2RefreshPreservesProtocolAndSessionIdentity() throws Exception {
                Fixture f = fixture();
                AuthResponse login = auth.loginHospitalV2(
                                new LoginRequest(f.email(), PASSWORD), f.organization(), host(f), null, null);
                CountDownLatch start = new CountDownLatch(1);
                Callable<RefreshAttempt> rotate = () -> {
                        start.await(10, TimeUnit.SECONDS);
                        try {
                                auth.refreshHospital(new RefreshRequest(login.refreshToken()), host(f),
                                                login.sessionId());
                                return new RefreshAttempt(true, null);
                        } catch (UnauthorizedException rejected) {
                                return new RefreshAttempt(false, rejected.getCode());
                        }
                };
                try (var pool = Executors.newFixedThreadPool(2)) {
                        var first = pool.submit(rotate);
                        var second = pool.submit(rotate);
                        start.countDown();
                        List<RefreshAttempt> attempts = List.of(first.get(20, TimeUnit.SECONDS),
                                        second.get(20, TimeUnit.SECONDS));
                        assertThat(attempts).filteredOn(attempt -> attempt.succeeded()).hasSize(1);
                        assertThat(attempts).filteredOn(attempt -> !attempt.succeeded()).hasSize(1);
                }
                assertThat(jdbc.queryForObject(
                                "SELECT session_protocol FROM refresh_tokens WHERE id = ?", String.class,
                                login.sessionId()))
                                .isEqualTo("HOSPITAL_V2");
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM refresh_tokens WHERE id = ?", Integer.class, login.sessionId()))
                                .isEqualTo(1);
        }

        @Test
        void refreshEndpointRejectsWrongTenantHostWithoutConsumingToken() throws Exception {
                Fixture cityCare = fixture();
                Fixture apollo = fixture();
                assertTenantHostResolves(cityCare);
                assertTenantHostResolves(apollo);
                AuthResponse login = auth.login(new LoginRequest(cityCare.email(), PASSWORD));
                String tokenHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                                .digest(login.refreshToken().getBytes(StandardCharsets.UTF_8)));

                mvc.perform(post("/api/v1/auth/refresh").header("Host", host(apollo))
                                .contentType("application/json")
                                .content(mapper.writeValueAsString(Map.of("refreshToken", login.refreshToken()))))
                                .andExpect(status().isUnauthorized());
                assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE user_id = ?", Integer.class,
                                cityCare.user())).isEqualTo(1);
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM refresh_tokens WHERE user_id = ? AND revoked_at IS NULL",
                                Integer.class, cityCare.user())).isEqualTo(1);
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM refresh_tokens WHERE token_hash = ? AND revoked_at IS NULL",
                                Integer.class, tokenHash)).isEqualTo(1);

                mvc.perform(post("/api/v1/auth/refresh").header("Host", host(cityCare))
                                .contentType("application/json")
                                .content(mapper.writeValueAsString(Map.of("refreshToken", login.refreshToken()))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("data.accessToken").isNotEmpty());
                assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE user_id = ?", Integer.class,
                                cityCare.user())).isEqualTo(2);
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM refresh_tokens WHERE user_id = ? AND revoked_at IS NULL",
                                Integer.class, cityCare.user())).isEqualTo(1);
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM refresh_tokens WHERE user_id = ? AND session_protocol <> 'LEGACY'",
                                Integer.class, cityCare.user())).isZero();
        }

        @Test
        void logoutCannotRevokeAnotherUsersTokenAndRevokesOwnSession() throws Exception {
                Fixture first = fixture();
                Fixture second = fixture();
                assertTenantHostResolves(first);
                assertTenantHostResolves(second);
                AuthResponse a = auth.login(new LoginRequest(first.email(), PASSWORD));
                AuthResponse anotherSession = auth.login(new LoginRequest(first.email(), PASSWORD));
                AuthResponse b = auth.login(new LoginRequest(second.email(), PASSWORD));
                assertThatThrownBy(() -> auth.logout(first.user(), new LogoutRequest(b.refreshToken())))
                                .isInstanceOf(UnauthorizedException.class);
                assertThat(auth.refresh(new RefreshRequest(b.refreshToken()), host(second)).accessToken()).isNotBlank();
                auth.logout(first.user(), new LogoutRequest(a.refreshToken()));
                mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + a.accessToken()))
                                .andExpect(status().isUnauthorized());
                assertThat(auth.refresh(new RefreshRequest(anotherSession.refreshToken()), host(first)).accessToken())
                                .isNotBlank();
        }

        @Test
        void duplicateEmailRequiresExplicitOrganization() {
                Fixture first = fixture();
                Fixture second = fixture();
                jdbc.update("UPDATE users SET email = ? WHERE id = ?", first.email(), second.user());
                assertThatThrownBy(() -> auth.login(new LoginRequest(first.email(), PASSWORD)))
                                .isInstanceOf(UnauthorizedException.class);
                assertThat(auth.login(new LoginRequest(first.email(), PASSWORD, second.organization())).user().id())
                                .isEqualTo(second.user());
        }

        @Test
        void labApiIsAvailableWithoutSubscriptionFeatureConfiguration() throws Exception {
                Fixture f = fixture();
                String token = auth.login(new LoginRequest(f.email(), PASSWORD)).accessToken();
                mvc.perform(get("/api/v1/lab-orders").header("Host", host(f))
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk());
        }

        @Test
        void mfaEndpointsFailClosedWhenFeatureDisabled() throws Exception {
                Fixture f = fixture();
                String token = auth.login(new LoginRequest(f.email(), PASSWORD)).accessToken();
                mvc.perform(post("/api/v1/auth/mfa/setup").header("Host", host(f))
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("error.code").value("MFA_DISABLED"));
                mvc.perform(post("/api/v1/auth/mfa/enable").header("Host", host(f))
                                .header("Authorization", "Bearer " + token)
                                .contentType("application/json")
                                .content(mapper.writeValueAsString(Map.of("code", "123456"))))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("error.code").value("MFA_DISABLED"));
                assertThat(jdbc.queryForObject("SELECT count(*) FROM user_mfa", Integer.class)).isZero();
        }

        private Fixture fixture() {
                UUID organization = UUID.randomUUID(), branch = UUID.randomUUID();
                UUID user = UUID.randomUUID(), role = UUID.randomUUID(), permission = UUID.randomUUID();
                String email = user + "@example.test";
                String slug = organization.toString().replace("-", "");
                jdbc.update("INSERT INTO organizations (id,name,code,slug,email,timezone,currency_code,status,created_at,updated_at) VALUES (?, 'Hospital', ?, ?, ?, 'UTC','INR','ACTIVE',now(),now())",
                                organization, organization.toString(), slug, email);
                jdbc.update("INSERT INTO hospital_urls (id,organization_id,url_slug,full_url,status,reserved_at,activated_at,created_at,updated_at) VALUES (?, ?, ?, ?, 'ACTIVE',now(),now(),now(),now())",
                                UUID.randomUUID(), organization, slug, "http://" + slug + ".localhost:5173");
                jdbc.update("INSERT INTO branches (id,organization_id,name,code,timezone,status,created_at,updated_at) VALUES (?, ?, 'Branch', ?, 'UTC','ACTIVE',now(),now())",
                                branch, organization, branch.toString());
                jdbc.update("INSERT INTO users (id,organization_id,first_name,last_name,email,status,account_status,created_at,updated_at) VALUES (?, ?, 'Test','User',?,'ACTIVE','ACTIVE',now(),now())",
                                user, organization, email);
                jdbc.update("INSERT INTO user_credentials (id,user_id,password_hash,failed_attempts,password_changed_at,must_change_password,created_at,updated_at) VALUES (?, ?, ?, 0,now(),false,now(),now())",
                                UUID.randomUUID(), user, encoder.encode(PASSWORD));
                jdbc.update("INSERT INTO user_branches (id,user_id,organization_id,branch_id,status,assigned_at,assigned_by) VALUES (?, ?, ?, ?, 'ACTIVE',now(),?)",
                                UUID.randomUUID(), user, organization, branch, user);
                jdbc.update("INSERT INTO roles (id,organization_id,code,name,scope_type,system_role,status,created_at,updated_at) VALUES (?, ?, 'DOCTOR','Doctor','ORGANIZATION',false,'ACTIVE',now(),now())",
                                role, organization);
                jdbc.update("INSERT INTO permissions (id,code,name,module,action,status,created_at) VALUES (?, 'OPD_VIEW','View OPD','OPD','VIEW','ACTIVE',now()) ON CONFLICT (code) DO NOTHING",
                                permission);
                permission = jdbc.queryForObject("SELECT id FROM permissions WHERE code='OPD_VIEW'", UUID.class);
                jdbc.update("INSERT INTO role_permissions (id,role_id,permission_id,created_at) VALUES (?, ?, ?, now())",
                                UUID.randomUUID(), role, permission);
                jdbc.update("INSERT INTO user_roles (id,user_id,role_id,organization_id,branch_id,status,assigned_at,assigned_by) VALUES (?, ?, ?, ?, ?, 'ACTIVE',now(),?)",
                                UUID.randomUUID(), user, role, organization, branch, user);
                Fixture fixture = new Fixture(organization, branch, user, role, email, slug);
                assertThat(environment.getProperty("hms.tenant.base-domain")).isEqualTo("localhost");
                assertTenantHostResolves(fixture);
                return fixture;
        }

        private String requestHospitalForgotPassword(Fixture tenant, String email) throws Exception {
                MvcResult response = mvc.perform(post("/api/v1/auth/forgot-password")
                                .header("Host", host(tenant))
                                .contentType("application/json")
                                .content(mapper.writeValueAsString(Map.of("email", email))))
                                .andExpect(status().isOk())
                                .andReturn();
                String body = response.getResponse().getContentAsString();
                String message = mapper.readTree(body).path("message").asText();
                assertThat(message).isEqualTo(
                                "If an account exists for this email, password reset instructions have been sent");
                assertThat(body).doesNotContain("EMAIL_NOT_FOUND", "PENDING_ACTIVATION", "NO_CREDENTIALS",
                                "ACCOUNT_INACTIVE", "ACCOUNT_DISABLED", "ACCOUNT_LOCKED", "otp", "resetToken");
                return message;
        }

        private void assertOtpSuppressed(Fixture tenant, String email, String reason) {
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM login_audit_logs WHERE organization_id = ?"
                                                + " AND email_attempted = ? AND event_type = 'PASSWORD_RESET_OTP_REQUEST'"
                                                + " AND success = false AND failure_reason = ?",
                                Integer.class, tenant.organization(), email, reason)).isEqualTo(1);
        }

        private void assertNoHospitalOtpCreated(Fixture tenant) {
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM password_reset_tokens WHERE user_id = ? AND otp_hash IS NOT NULL",
                                Integer.class, tenant.user())).isZero();
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM notifications WHERE event_type = 'HOSPITAL_PASSWORD_RESET_OTP'"
                                                + " AND recipient = ?",
                                Integer.class, tenant.email())).isZero();
        }

        @Test
        void branchSelectionIssuesValidatedTokenAndMeReflectsItsSelectedScope() throws Exception {
                Fixture f = fixture();
                UUID secondBranch = UUID.randomUUID();
                jdbc.update("INSERT INTO branches (id,organization_id,name,code,timezone,status,created_at,updated_at) VALUES (?, ?, 'Second branch', ?, 'UTC','ACTIVE',now(),now())",
                                secondBranch, f.organization(), secondBranch.toString());
                jdbc.update("INSERT INTO user_branches (id,user_id,organization_id,branch_id,status,assigned_at,assigned_by) VALUES (?, ?, ?, ?, 'ACTIVE',now(),?)",
                                UUID.randomUUID(), f.user(), f.organization(), secondBranch, f.user());
                String original = auth.login(new LoginRequest(f.email(), PASSWORD)).accessToken();
                var result = mvc.perform(post("/api/v1/me/branches/{id}/select", secondBranch).header("Host", host(f))
                                .header("Authorization", "Bearer " + original))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("data.id").value(secondBranch.toString())).andReturn();
                String selected = mapper.readTree(result.getResponse().getContentAsString()).path("data")
                                .path("accessToken").asText();
                mvc.perform(get("/api/v1/me").header("Host", host(f)).header("Authorization", "Bearer " + selected))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("data.branchId").value(secondBranch.toString()))
                                .andExpect(jsonPath("data.permissions").isEmpty());
                mvc.perform(post("/api/v1/me/branches/{id}/select", UUID.randomUUID()).header("Host", host(f))
                                .header("Authorization", "Bearer " + selected))
                                .andExpect(status().isForbidden());
        }

        @Test
        void sessionV2BranchSelectionTokenIsRejectedAfterLogout() throws Exception {
                Fixture f = fixture();
                UUID secondBranch = UUID.randomUUID();
                jdbc.update("INSERT INTO branches (id,organization_id,name,code,timezone,status,created_at,updated_at) VALUES (?, ?, 'Second branch', ?, 'UTC','ACTIVE',now(),now())",
                                secondBranch, f.organization(), secondBranch.toString());
                jdbc.update("INSERT INTO user_branches (id,user_id,organization_id,branch_id,status,assigned_at,assigned_by) VALUES (?, ?, ?, ?, 'ACTIVE',now(),?)",
                                UUID.randomUUID(), f.user(), f.organization(), secondBranch, f.user());

                MvcResult login = mvc.perform(post("/api/v1/auth/login")
                                .header("Host", host(f))
                                .header("X-HMS-Refresh-Protocol", "session-v2")
                                .contentType("application/json")
                                .content(mapper.writeValueAsString(Map.of("email", f.email(), "password", PASSWORD))))
                                .andExpect(status().isOk())
                                .andReturn();
                String sessionId = login.getResponse().getHeader("X-HMS-Refresh-Session-Id");
                assertThat(sessionId).isNotBlank();
                UUID.fromString(sessionId);
                Cookie refreshCookie = scopedCookie(login, "hms-hospital-refresh-" + sessionId);
                Cookie csrfCookie = scopedCookie(login, "hms-hospital-csrf-" + sessionId);
                String accessToken = mapper.readTree(login.getResponse().getContentAsString())
                                .path("data").path("accessToken").asText();

                MvcResult selection = mvc.perform(post("/api/v1/me/branches/{id}/select", secondBranch)
                                .header("Host", host(f))
                                .header("Authorization", "Bearer " + accessToken))
                                .andExpect(status().isOk())
                                .andReturn();
                String selectedAccessToken = mapper.readTree(selection.getResponse().getContentAsString())
                                .path("data").path("accessToken").asText();

                mvc.perform(get("/api/v1/me")
                                .header("Host", host(f))
                                .header("Authorization", "Bearer " + selectedAccessToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("data.branchId").value(secondBranch.toString()));

                mvc.perform(post("/api/v1/auth/logout")
                                .header("Host", host(f))
                                .header("X-HMS-Refresh-Protocol", "session-v2")
                                .header("X-HMS-Refresh-Session-Id", sessionId)
                                .header("X-CSRF-Token", csrfCookie.getValue())
                                .header("Authorization", "Bearer " + selectedAccessToken)
                                .cookie(refreshCookie, csrfCookie))
                                .andExpect(status().isOk());

                mvc.perform(get("/api/v1/me")
                                .header("Host", host(f))
                                .header("Authorization", "Bearer " + selectedAccessToken))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        void sessionV2LogoutRejectsAnotherSessionsRefreshCookieWithoutRevokingEitherSession() throws Exception {
                Fixture f = fixture();
                MvcResult first = sessionV2Login(f);
                MvcResult second = sessionV2Login(f);
                UUID firstSessionId = UUID.fromString(first.getResponse().getHeader("X-HMS-Refresh-Session-Id"));
                UUID secondSessionId = UUID.fromString(second.getResponse().getHeader("X-HMS-Refresh-Session-Id"));
                Cookie firstCsrf = scopedCookie(first, "hms-hospital-csrf-" + firstSessionId);
                Cookie secondRefresh = scopedCookie(second, "hms-hospital-refresh-" + secondSessionId);

                mvc.perform(sessionV2Logout(f, firstSessionId, secondRefresh.getValue(),
                                firstCsrf.getValue(), firstCsrf.getValue(), null))
                                .andExpect(status().isUnauthorized());

                assertSessionActive(firstSessionId);
                assertSessionActive(secondSessionId);
        }

        @Test
        void sessionV2LogoutRejectsInvalidOrMissingRefreshCookieWithoutRevokingSession() throws Exception {
                Fixture f = fixture();
                MvcResult login = sessionV2Login(f);
                UUID sessionId = UUID.fromString(login.getResponse().getHeader("X-HMS-Refresh-Session-Id"));
                Cookie csrf = scopedCookie(login, "hms-hospital-csrf-" + sessionId);

                mvc.perform(sessionV2Logout(f, sessionId, "not-a-valid-refresh-cookie",
                                csrf.getValue(), csrf.getValue(), null))
                                .andExpect(status().isUnauthorized());
                assertSessionActive(sessionId);

                mvc.perform(sessionV2Logout(f, sessionId, null, csrf.getValue(), csrf.getValue(), null))
                                .andExpect(status().isUnauthorized());
                assertSessionActive(sessionId);
        }

        @Test
        void sessionV2LogoutRejectsIncorrectCsrfWithoutRevokingSession() throws Exception {
                Fixture f = fixture();
                MvcResult login = sessionV2Login(f);
                UUID sessionId = UUID.fromString(login.getResponse().getHeader("X-HMS-Refresh-Session-Id"));
                Cookie refresh = scopedCookie(login, "hms-hospital-refresh-" + sessionId);
                Cookie csrf = scopedCookie(login, "hms-hospital-csrf-" + sessionId);

                mvc.perform(sessionV2Logout(f, sessionId, refresh.getValue(), csrf.getValue(), "incorrect-csrf", null))
                                .andExpect(status().isUnauthorized());

                assertSessionActive(sessionId);
        }

        @Test
        void concurrentRefreshCannotMakeMismatchedLogoutRevokeTheTargetSession() throws Exception {
                Fixture f = fixture();
                MvcResult first = sessionV2Login(f);
                MvcResult second = sessionV2Login(f);
                UUID firstSessionId = UUID.fromString(first.getResponse().getHeader("X-HMS-Refresh-Session-Id"));
                UUID secondSessionId = UUID.fromString(second.getResponse().getHeader("X-HMS-Refresh-Session-Id"));
                Cookie firstRefresh = scopedCookie(first, "hms-hospital-refresh-" + firstSessionId);
                Cookie firstCsrf = scopedCookie(first, "hms-hospital-csrf-" + firstSessionId);
                Cookie secondRefresh = scopedCookie(second, "hms-hospital-refresh-" + secondSessionId);
                CountDownLatch start = new CountDownLatch(1);
                Callable<Integer> mismatchedLogout = () -> {
                        start.await(10, TimeUnit.SECONDS);
                        return mvc.perform(sessionV2Logout(f, firstSessionId, secondRefresh.getValue(),
                                        firstCsrf.getValue(), firstCsrf.getValue(), null))
                                        .andReturn().getResponse().getStatus();
                };
                Callable<Integer> refresh = () -> {
                        start.await(10, TimeUnit.SECONDS);
                        return mvc.perform(post("/api/v1/auth/refresh")
                                        .header("Host", host(f))
                                        .header("X-HMS-Refresh-Protocol", "session-v2")
                                        .header("X-HMS-Refresh-Session-Id", firstSessionId.toString())
                                        .header("X-CSRF-Token", firstCsrf.getValue())
                                        .cookie(firstRefresh, firstCsrf))
                                        .andReturn().getResponse().getStatus();
                };
                try (var pool = Executors.newFixedThreadPool(2)) {
                        var logoutResult = pool.submit(mismatchedLogout);
                        var refreshResult = pool.submit(refresh);
                        start.countDown();
                        assertThat(logoutResult.get(20, TimeUnit.SECONDS)).isEqualTo(401);
                        assertThat(refreshResult.get(20, TimeUnit.SECONDS)).isEqualTo(200);
                }

                assertSessionActive(firstSessionId);
                assertSessionActive(secondSessionId);
        }

        private MvcResult sessionV2Login(Fixture f) throws Exception {
                return mvc.perform(post("/api/v1/auth/login")
                                .header("Host", host(f))
                                .header("X-HMS-Refresh-Protocol", "session-v2")
                                .contentType("application/json")
                                .content(mapper.writeValueAsString(Map.of("email", f.email(), "password", PASSWORD))))
                                .andExpect(status().isOk())
                                .andReturn();
        }

        private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder sessionV2Logout(
                        Fixture f, UUID sessionId, String refreshValue, String csrfCookieValue,
                        String csrfHeaderValue, String accessToken) {
                var request = post("/api/v1/auth/logout")
                                .header("Host", host(f))
                                .header("X-HMS-Refresh-Protocol", "session-v2")
                                .header("X-HMS-Refresh-Session-Id", sessionId.toString())
                                .header("X-CSRF-Token", csrfHeaderValue)
                                .cookie(new Cookie("hms-hospital-csrf-" + sessionId, csrfCookieValue));
                if (refreshValue != null) {
                        request.cookie(new Cookie("hms-hospital-refresh-" + sessionId, refreshValue));
                }
                if (accessToken != null)
                        request.header("Authorization", "Bearer " + accessToken);
                return request;
        }

        private void assertSessionActive(UUID sessionId) {
                assertThat(jdbc.queryForObject(
                                "SELECT revoked_at IS NULL FROM refresh_tokens WHERE id = ?", Boolean.class, sessionId))
                                .isTrue();
        }

        private static Cookie scopedCookie(MvcResult response, String name) {
                String prefix = name + "=";
                String setCookie = response.getResponse().getHeaders("Set-Cookie").stream()
                                .filter(value -> value.startsWith(prefix))
                                .findFirst()
                                .orElseThrow(() -> new AssertionError("Missing session-scoped cookie: " + name));
                String value = setCookie.substring(prefix.length()).split(";", 2)[0];
                assertThat(value).isNotBlank();
                return new Cookie(name, value);
        }

        @Test
        void platformForgotPasswordIgnoresCallerSuppliedOrganizationId() throws Exception {
                Fixture f = fixture();
                mvc.perform(post("/api/v1/auth/forgot-password").contentType("application/json")
                                .content(mapper.writeValueAsString(
                                                Map.of("email", f.email(), "organizationId", f.organization()))))
                                .andExpect(status().isOk());
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM password_reset_tokens WHERE user_id = ?", Integer.class, f.user()))
                                .isZero();
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM login_audit_logs WHERE email_attempted = ?"
                                                + " AND event_type = 'PASSWORD_RESET_REQUEST' AND success = false"
                                                + " AND failure_reason = 'ACCOUNT_NOT_FOUND'",
                                Integer.class, f.email()))
                                .isEqualTo(1);
        }

        @Test
        void hospitalOtpResetIsTenantScopedSingleUseAndRevokesExistingSession() throws Exception {
                Fixture hospital = fixture();
                Fixture anotherHospital = fixture();
                AuthResponse oldSession = auth.login(new LoginRequest(hospital.email(), PASSWORD));
                String request = mapper.writeValueAsString(Map.of("email", hospital.email()));
                mvc.perform(post("/api/v1/auth/forgot-password").header("Host", host(hospital))
                                .contentType("application/json").content(request))
                                .andExpect(status().isOk());
                String emailBody = jdbc.queryForObject(
                                "SELECT body FROM notifications WHERE event_type = 'HOSPITAL_PASSWORD_RESET_OTP' AND recipient = ? ORDER BY created_at DESC LIMIT 1",
                                String.class, hospital.email());
                assertThat(emailBody).contains("http://" + host(hospital) + ":5173/forgot-password?otp=1");
                java.util.regex.Matcher code = java.util.regex.Pattern.compile("code is ([0-9]{6})").matcher(emailBody);
                assertThat(code.find()).isTrue();
                String otp = code.group(1);
                mvc.perform(post("/api/v1/auth/forgot-password").header("Host", host(hospital))
                                .contentType("application/json").content(request))
                                .andExpect(status().isOk());
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM password_reset_tokens WHERE user_id = ? AND otp_hash IS NOT NULL",
                                Integer.class, hospital.user())).isEqualTo(1);
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM login_audit_logs WHERE user_id = ?"
                                                + " AND event_type = 'PASSWORD_RESET_OTP_REQUEST'"
                                                + " AND success = false AND failure_reason = 'OTP_COOLDOWN'",
                                Integer.class, hospital.user())).isEqualTo(1);
                String wrongOtp = otp.equals("000000") ? "000001" : "000000";
                mvc.perform(post("/api/v1/auth/verify-reset-otp").header("Host", host(hospital))
                                .contentType("application/json")
                                .content(mapper.writeValueAsString(Map.of("email", hospital.email(), "otp", wrongOtp))))
                                .andExpect(status().isBadRequest());
                assertThat(jdbc.queryForObject(
                                "SELECT otp_attempts FROM password_reset_tokens WHERE user_id = ? AND otp_hash IS NOT NULL",
                                Integer.class, hospital.user())).isEqualTo(1);
                String verify = mapper.writeValueAsString(Map.of("email", hospital.email(), "otp", otp));
                mvc.perform(post("/api/v1/auth/verify-reset-otp").header("Host", host(anotherHospital))
                                .contentType("application/json").content(verify))
                                .andExpect(status().isBadRequest());
                String verificationResponse = mvc
                                .perform(post("/api/v1/auth/verify-reset-otp").header("Host", host(hospital))
                                                .contentType("application/json").content(verify))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
                String resetToken = mapper.readTree(verificationResponse).path("data").path("resetToken").asText();
                assertThat(resetToken).isNotBlank();
                mvc.perform(post("/api/v1/auth/verify-reset-otp").header("Host", host(hospital))
                                .contentType("application/json").content(verify))
                                .andExpect(status().isBadRequest());
                String reset = mapper.writeValueAsString(
                                Map.of("token", resetToken, "newPassword", "Changed-regression-password-42"));
                mvc.perform(post("/api/v1/auth/reset-password").header("Host", host(anotherHospital))
                                .contentType("application/json").content(reset))
                                .andExpect(status().isBadRequest());
                mvc.perform(post("/api/v1/auth/reset-password").header("Host", host(hospital))
                                .contentType("application/json").content(reset))
                                .andExpect(status().isOk());
                mvc.perform(post("/api/v1/auth/reset-password").header("Host", host(hospital))
                                .contentType("application/json").content(reset))
                                .andExpect(status().isBadRequest());
                mvc.perform(get("/api/v1/me").header("Host", host(hospital))
                                .header("Authorization", "Bearer " + oldSession.accessToken()))
                                .andExpect(status().isUnauthorized());
                assertThatThrownBy(() -> auth.refresh(new RefreshRequest(oldSession.refreshToken()), host(hospital)))
                                .isInstanceOf(UnauthorizedException.class);
                assertThat(auth.login(new LoginRequest(hospital.email(), "Changed-regression-password-42"))
                                .accessToken()).isNotBlank();
        }

        @Test
        void hospitalOtpEligibilityIsTenantScopedAndSuppressesIneligibleAccounts() throws Exception {
                Fixture hospital = fixture();
                Fixture otherHospital = fixture();
                Fixture lockedAccount = fixture();

                String unknownEmail = "unknown-" + UUID.randomUUID() + "@example.test";
                String genericMessage = requestHospitalForgotPassword(hospital, unknownEmail);
                assertOtpSuppressed(hospital, unknownEmail, "EMAIL_NOT_FOUND");
                assertThat(requestHospitalForgotPassword(hospital, otherHospital.email()))
                                .isEqualTo(genericMessage);
                assertOtpSuppressed(hospital, otherHospital.email(), "EMAIL_NOT_FOUND");
                assertNoHospitalOtpCreated(otherHospital);

                jdbc.update("UPDATE users SET account_status = 'PENDING_ACTIVATION' WHERE id = ?", hospital.user());
                assertThat(requestHospitalForgotPassword(hospital, hospital.email())).isEqualTo(genericMessage);
                assertOtpSuppressed(hospital, hospital.email(), "PENDING_ACTIVATION");
                assertNoHospitalOtpCreated(hospital);

                jdbc.update("UPDATE users SET account_status = 'DISABLED' WHERE id = ?", hospital.user());
                assertThat(requestHospitalForgotPassword(hospital, hospital.email())).isEqualTo(genericMessage);
                assertOtpSuppressed(hospital, hospital.email(), "ACCOUNT_DISABLED");
                assertNoHospitalOtpCreated(hospital);

                jdbc.update("UPDATE users SET account_status = 'ACTIVE', status = 'INACTIVE' WHERE id = ?",
                                hospital.user());
                assertThat(requestHospitalForgotPassword(hospital, hospital.email())).isEqualTo(genericMessage);
                assertOtpSuppressed(hospital, hospital.email(), "ACCOUNT_INACTIVE");
                assertNoHospitalOtpCreated(hospital);

                jdbc.update("UPDATE users SET status = 'ACTIVE' WHERE id = ?", hospital.user());
                jdbc.update("DELETE FROM user_credentials WHERE user_id = ?", otherHospital.user());
                assertThat(requestHospitalForgotPassword(otherHospital, otherHospital.email()))
                                .isEqualTo(genericMessage);
                assertOtpSuppressed(otherHospital, otherHospital.email(), "NO_CREDENTIALS");
                assertNoHospitalOtpCreated(otherHospital);

                jdbc.update("UPDATE user_credentials SET locked_until = now() + interval '10 minutes' WHERE user_id = ?",
                                lockedAccount.user());
                assertThat(requestHospitalForgotPassword(lockedAccount, lockedAccount.email()))
                                .isEqualTo(genericMessage);
                assertOtpSuppressed(lockedAccount, lockedAccount.email(), "ACCOUNT_LOCKED");
                assertNoHospitalOtpCreated(lockedAccount);
        }

        @Test
        void concurrentRecoveryEnrollmentWithOneOtpSucceedsOnlyOnce() throws Exception {
                Fixture hospital = fixture();
                AuthResponse authenticatedSession = auth.loginHospitalV2(
                                new LoginRequest(hospital.email(), PASSWORD),
                                hospital.organization(), host(hospital), null, null);
                mvc.perform(post("/api/v1/auth/forgot-password").header("Host", host(hospital))
                                .contentType("application/json")
                                .content(mapper.writeValueAsString(Map.of("email", hospital.email()))))
                                .andExpect(status().isOk());
                String emailBody = jdbc.queryForObject(
                                "SELECT body FROM notifications WHERE event_type = 'HOSPITAL_PASSWORD_RESET_OTP' AND recipient = ? ORDER BY created_at DESC LIMIT 1",
                                String.class, hospital.email());
                java.util.regex.Matcher code = java.util.regex.Pattern.compile("code is ([0-9]{6})")
                                .matcher(emailBody);
                assertThat(code.find()).isTrue();
                String payload = mapper.writeValueAsString(
                                Map.of("email", hospital.email(), "otp", code.group(1)));
                CountDownLatch start = new CountDownLatch(1);
                Callable<MvcResult> enroll = () -> {
                        start.await(10, TimeUnit.SECONDS);
                        return mvc.perform(post("/api/v1/auth/verify-reset-otp")
                                        .header("Host", host(hospital))
                                        .header("Authorization", "Bearer " + authenticatedSession.accessToken())
                                        .header("X-HMS-Refresh-Session-Id", authenticatedSession.sessionId().toString())
                                        .contentType("application/json")
                                        .content(payload))
                                        .andReturn();
                };
                try (var pool = Executors.newFixedThreadPool(2)) {
                        var first = pool.submit(enroll);
                        var second = pool.submit(enroll);
                        start.countDown();
                        List<MvcResult> attempts = List.of(
                                        first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
                        assertThat(attempts.stream().map(result -> result.getResponse().getStatus()).toList())
                                        .containsExactlyInAnyOrder(200, 400);
                        MvcResult success = attempts.stream()
                                        .filter(result -> result.getResponse().getStatus() == 200)
                                        .findFirst().orElseThrow();
                        String proofCookie = success.getResponse().getHeaders("Set-Cookie").stream()
                                        .filter(value -> value.startsWith(
                                                        "__Secure-hms-hospital-recovery-"
                                                                        + authenticatedSession.sessionId() + "="))
                                        .findFirst().orElseThrow();
                        assertThat(proofCookie).contains("HttpOnly", "Secure", "SameSite=Strict")
                                        .contains("Path=/api/v1/auth/hospital/session-recovery-v2/"
                                                        + authenticatedSession.sessionId() + "/logout");
                        String proof = proofCookie.substring(proofCookie.indexOf('=') + 1)
                                        .split(";", 2)[0];
                        assertThat(success.getResponse().getContentAsString()).doesNotContain(proof);
                        assertThat(success.getResponse().getContentAsString()).doesNotContain("resetToken");
                }
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM refresh_tokens WHERE id = ? AND recovery_secret_hash IS NOT NULL",
                                Integer.class, authenticatedSession.sessionId())).isEqualTo(1);
        }

        @Test
        void recoveryLogoutRevokesOnlyItsSessionAndAuditsOnce() throws Exception {
                Fixture hospital = fixture();
                AuthResponse target = auth.loginHospitalV2(
                                new LoginRequest(hospital.email(), PASSWORD),
                                hospital.organization(), host(hospital), null, null);
                AuthResponse other = auth.loginHospitalV2(
                                new LoginRequest(hospital.email(), PASSWORD),
                                hospital.organization(), host(hospital), null, null);
                String proof = "integration-proof-" + UUID.randomUUID();
                jdbc.update(
                                "UPDATE refresh_tokens SET recovery_secret_hash = ?, recovery_issued_at = now(), recovery_expires_at = now() + interval '30 days' WHERE id = ?",
                                sha256Hex(proof), target.sessionId());

                MvcResult missingProof = recoveryLogout(hospital, target.sessionId(), null);
                assertThat(missingProof.getResponse().getStatus()).isEqualTo(401);
                assertThat(missingProof.getResponse().getHeaders("Set-Cookie"))
                                        .anyMatch(cookie -> cookie.startsWith(
                                                        "hms-hospital-refresh-" + target.sessionId() + "=")
                                                        && cookie.contains("Max-Age=0"));
                assertThat(jdbc.queryForObject(
                                        "SELECT revoked_at FROM refresh_tokens WHERE id = ?", Instant.class,
                                        target.sessionId())).isNull();

                MvcResult crossOrigin = recoveryLogout(
                                hospital, target.sessionId(), proof, "http://attacker.invalid", "cross-site");
                assertThat(crossOrigin.getResponse().getStatus()).isIn(401, 403);
                assertThat(jdbc.queryForObject(
                                "SELECT revoked_at FROM refresh_tokens WHERE id = ?", Instant.class,
                                target.sessionId())).isNull();

                MvcResult invalid = recoveryLogout(hospital, target.sessionId(), "invalid-proof");
                assertThat(invalid.getResponse().getStatus()).isEqualTo(401);
                assertThat(invalid.getResponse().getHeaders("Set-Cookie"))
                                .anyMatch(cookie -> cookie.startsWith(
                                                "hms-hospital-refresh-" + target.sessionId() + "=")
                                                && cookie.contains("Max-Age=0"))
                                .anyMatch(cookie -> cookie.startsWith(
                                                "__Secure-hms-hospital-recovery-" + target.sessionId() + "=")
                                                && cookie.contains("Max-Age=0")
                                                && cookie.contains("Path=/api/v1/auth/hospital/session-recovery-v2/"
                                                                + target.sessionId() + "/logout"))
                                .anyMatch(cookie -> cookie.startsWith(
                                                "__Secure-hms-hospital-recovery-" + target.sessionId() + "=")
                                                && cookie.contains("Max-Age=0")
                                                && cookie.contains("Path=/api/v1/auth/hospital/session-recovery/"))
                                .anyMatch(cookie -> cookie.startsWith(
                                                "__Secure-hms-hospital-recovery-" + target.sessionId() + "=")
                                                && cookie.contains("Max-Age=0")
                                                && cookie.contains("Path=/api/v1/auth/hospital/session-recovery/logout"));
                assertThat(jdbc.queryForObject(
                                "SELECT revoked_at FROM refresh_tokens WHERE id = ?", Instant.class,
                                target.sessionId())).isNull();
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM audit_logs WHERE entity_id = ? AND module = 'AUTH_SESSION' AND action = 'SESSION_REVOKED'",
                                Integer.class, target.sessionId())).isZero();

                jdbc.update("UPDATE refresh_tokens SET recovery_issued_at = now() - interval '30 days', recovery_expires_at = now() - interval '1 second' WHERE id = ?",
                                target.sessionId());
                MvcResult expiredProof = recoveryLogout(hospital, target.sessionId(), proof);
                assertThat(expiredProof.getResponse().getStatus()).isEqualTo(401);
                assertThat(jdbc.queryForObject(
                                "SELECT revoked_at FROM refresh_tokens WHERE id = ?", Instant.class,
                                target.sessionId())).isNull();
                jdbc.update("UPDATE refresh_tokens SET recovery_issued_at = now(), recovery_expires_at = now() + interval '30 days' WHERE id = ?",
                                target.sessionId());

                MvcResult success = recoveryLogout(hospital, target.sessionId(), proof);
                assertThat(success.getResponse().getStatus()).isEqualTo(200);
                String responseBody = success.getResponse().getContentAsString();
                assertThat(responseBody.contains(proof)).isFalse();
                String expiredCookie = success.getResponse().getHeaders("Set-Cookie").stream()
                                .filter(value -> value.startsWith(
                                                "__Secure-hms-hospital-recovery-" + target.sessionId() + "="))
                                .findFirst().orElseThrow();
                assertThat(expiredCookie).contains("HttpOnly", "Secure", "SameSite=Strict", "Max-Age=0")
                                .contains("Path=/api/v1/auth/hospital/session-recovery-v2/"
                                                + target.sessionId() + "/logout");

                assertThat(jdbc.queryForObject(
                                "SELECT revoked_at FROM refresh_tokens WHERE id = ?", Instant.class,
                                target.sessionId())).isNotNull();
                assertThat(jdbc.queryForObject(
                                "SELECT revoked_at FROM refresh_tokens WHERE id = ?", Instant.class,
                                other.sessionId())).isNull();
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM audit_logs WHERE entity_id = ? AND module = 'AUTH_SESSION' AND action = 'SESSION_REVOKED'",
                                Integer.class, target.sessionId())).isEqualTo(1);
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM audit_logs WHERE entity_id = ? AND module = 'AUTH_SESSION' AND action = 'SESSION_REVOKED' AND user_id IS NULL",
                                Integer.class, target.sessionId())).isEqualTo(1);
                String auditSnapshot = jdbc.queryForObject(
                                "SELECT new_values::text FROM audit_logs WHERE entity_id = ? AND module = 'AUTH_SESSION' AND action = 'SESSION_REVOKED'",
                                String.class, target.sessionId());
                assertThat(auditSnapshot).contains("RECOVERY_PROOF_HOLDER", hospital.user().toString());

                MvcResult duplicate = recoveryLogout(hospital, target.sessionId(), proof);
                assertThat(duplicate.getResponse().getStatus()).isEqualTo(200);
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM audit_logs WHERE entity_id = ? AND module = 'AUTH_SESSION' AND action = 'SESSION_REVOKED'",
                                Integer.class, target.sessionId())).isEqualTo(1);
        }

        private MvcResult recoveryLogout(Fixture hospital, UUID sessionId, String proof) throws Exception {
                return recoveryLogout(hospital, sessionId, proof,
                                "http://" + host(hospital), "same-origin");
        }

        private MvcResult recoveryLogout(
                        Fixture hospital, UUID sessionId, String proof, String origin, String fetchSite)
                        throws Exception {
                var request = post("/api/v1/auth/hospital/session-recovery-v2/" + sessionId + "/logout")
                                .header("Host", host(hospital))
                                .header("Origin", origin)
                                .header("Sec-Fetch-Site", fetchSite)
                                .header("Sec-Fetch-Mode", "same-origin")
                                .header("X-HMS-Refresh-Session-Id", sessionId.toString());
                if (proof != null) {
                        request.cookie(new Cookie("__Secure-hms-hospital-recovery-" + sessionId, proof));
                }
                return mvc.perform(request).andReturn();
        }

        @Test
        void forgotPasswordNeverEnumeratesAccountsOrCreatesTokensForUnknownEmail() throws Exception {
                String email = "nobody-" + UUID.randomUUID() + "@example.test";
                int tokensBefore = Objects.requireNonNull(
                                jdbc.queryForObject("SELECT count(*) FROM password_reset_tokens", Integer.class),
                                "Password-reset token count query returned null");
                // Scope the audit assertion to this test's own delta: the shared integration
                // database may
                // already hold ACCOUNT_NOT_FOUND rows from earlier tests, so an absolute count
                // is not
                // idempotent across repeated or reordered executions.
                int auditBefore = Objects.requireNonNull(jdbc.queryForObject(
                                "SELECT count(*) FROM login_audit_logs WHERE event_type = 'PASSWORD_RESET_REQUEST'"
                                                + " AND success = false AND failure_reason = 'ACCOUNT_NOT_FOUND'",
                                Integer.class),
                                "Login-audit count query returned null");
                mvc.perform(post("/api/v1/auth/forgot-password").contentType("application/json")
                                .content(mapper.writeValueAsString(Map.of("email", email))))
                                .andExpect(status().isOk());
                assertThat(jdbc.queryForObject("SELECT count(*) FROM password_reset_tokens", Integer.class))
                                .isEqualTo(tokensBefore);
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM login_audit_logs WHERE event_type = 'PASSWORD_RESET_REQUEST'"
                                                + " AND success = false AND failure_reason = 'ACCOUNT_NOT_FOUND'",
                                Integer.class))
                                .isEqualTo(auditBefore + 1);
        }

        @Test
        void activeSessionsCanBeListedAndRevokedIndividually() throws Exception {
                Fixture f = fixture();
                AuthResponse response = auth.login(new LoginRequest(f.email(), PASSWORD));
                var listing = mvc.perform(get("/api/v1/auth/sessions").header("Host", host(f))
                                .header("Authorization", "Bearer " + response.accessToken()))
                                .andExpect(status().isOk()).andExpect(jsonPath("data.length()").value(1)).andReturn();
                UUID sessionId = UUID.fromString(mapper.readTree(listing.getResponse().getContentAsString())
                                .path("data").get(0).path("id").asText());
                mvc.perform(delete("/api/v1/auth/sessions/{id}", sessionId).header("Host", host(f))
                                .header("Authorization", "Bearer " + response.accessToken()))
                                .andExpect(status().isOk());
                mvc.perform(get("/api/v1/auth/sessions").header("Host", host(f))
                                .header("Authorization", "Bearer " + response.accessToken()))
                                .andExpect(status().isUnauthorized());
                assertThatThrownBy(() -> auth.refresh(new RefreshRequest(response.refreshToken()), host(f)))
                                .isInstanceOf(UnauthorizedException.class);
        }

        @Test
        void logoutAllRevokesEverySessionAndAllAccessTokens() throws Exception {
                Fixture f = fixture();
                AuthResponse first = auth.login(new LoginRequest(f.email(), PASSWORD));
                AuthResponse second = auth.login(new LoginRequest(f.email(), PASSWORD));
                mvc.perform(post("/api/v1/auth/logout-all").header("Host", host(f))
                                .header("Authorization", "Bearer " + first.accessToken()))
                                .andExpect(status().isOk());
                mvc.perform(get("/api/v1/me").header("Host", host(f))
                                .header("Authorization", "Bearer " + first.accessToken()))
                                .andExpect(status().isUnauthorized());
                assertThatThrownBy(() -> auth.refresh(new RefreshRequest(first.refreshToken()), host(f)))
                                .isInstanceOf(UnauthorizedException.class);
                assertThatThrownBy(() -> auth.refresh(new RefreshRequest(second.refreshToken()), host(f)))
                                .isInstanceOf(UnauthorizedException.class);
                assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM refresh_tokens WHERE user_id = ? AND revoked_at IS NULL",
                                Integer.class, f.user())).isZero();
        }

        private record Fixture(UUID organization, UUID branch, UUID user, UUID role, String email, String slug) {
        }

        private record RefreshAttempt(boolean succeeded, String errorCode) {
        }

        private static String host(Fixture fixture) {
                return fixture.slug() + ".localhost";
        }

        private static String sha256Hex(String value) throws Exception {
                return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                                .digest(value.getBytes(StandardCharsets.UTF_8)));
        }

        private void assertTenantHostResolves(Fixture fixture) {
                var resolution = tenantHostResolver.classify(host(fixture));
                assertThat(resolution.type()).isEqualTo(TenantHostResolver.HostType.TENANT);
                assertThat(resolution.organizationId()).isEqualTo(fixture.organization());
        }
}
