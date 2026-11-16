package com.hms.modules.auth;

import com.hms.testing.PostgresTestDatabase;



import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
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
import com.hms.common.exception.UnauthorizedException;
import com.hms.security.JwtAccessTokenClaims;
import com.hms.security.JwtAccessTokenService;
@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=none", "logging.level.root=WARN",
        "hms.tenant.base-domain=localhost"})
@AutoConfigureMockMvc
@EnabledIf("databaseAvailable")
class AuthenticationIntegrationTests {
    static boolean databaseAvailable() { return PostgresTestDatabase.available(); }
    @DynamicPropertySource static void database(DynamicPropertyRegistry properties) { PostgresTestDatabase.configure(properties); }
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired PasswordEncoder encoder;
    @Autowired AuthService auth;
    @Autowired JwtAccessTokenService tokens;
    @Autowired TenantHostResolver tenantHostResolver;
    @Autowired Environment environment;
    private static final String PASSWORD = "Regression-only-password-42";

    @Test void loginUsesHashedCredentialsAndRefreshTokensAndCurrentPermissions() throws Exception {
        Fixture f = fixture();
        AuthResponse response = auth.login(new LoginRequest(f.email(), PASSWORD));
        assertThat(response.permissions()).contains("OPD_VIEW");
        assertThat(jdbc.queryForObject("SELECT token_hash FROM refresh_tokens WHERE user_id = ?", String.class, f.user()))
                .hasSize(64).isNotEqualTo(response.refreshToken());
        assertThat(jdbc.queryForObject("SELECT password_hash FROM user_credentials WHERE user_id = ?", String.class, f.user()))
                .isNotEqualTo(PASSWORD);
        mvc.perform(get("/api/v1/me").header("Host", host(f))
                        .header("Authorization", "Bearer " + response.accessToken()))
                .andExpect(status().isOk()).andExpect(jsonPath("data.id").value(f.user().toString()));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM login_audit_logs WHERE user_id = ? AND success = true", Integer.class, f.user()))
                .isEqualTo(1);
    }

    @Test void disabledRoleLosesItsPermissionsImmediatelyEvenWithExistingJwt() throws Exception {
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

    @Test void disabledUserAndRevokedBranchCannotUseExistingJwt() throws Exception {
        Fixture f = fixture();
        String token = auth.login(new LoginRequest(f.email(), PASSWORD)).accessToken();
        jdbc.update("UPDATE user_branches SET status = 'INACTIVE' WHERE user_id = ?", f.user());
        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("error.code").value("UNAUTHORIZED"));
        jdbc.update("UPDATE user_branches SET status = 'ACTIVE' WHERE user_id = ?", f.user());
        jdbc.update("UPDATE users SET status = 'INACTIVE' WHERE id = ?", f.user());
        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
    }

    @Test void signedButMalformedOrCrossTenantClaimsAreRejected() throws Exception {
        Fixture f = fixture();
        for (String organization : List.of(UUID.randomUUID().toString(), "not-a-uuid")) {
            String token = tokens.createAccessToken(new JwtAccessTokenClaims(f.user().toString(), f.user().toString(),
                    organization, f.branch().toString(), List.of("SUPER_ADMIN"), List.of("ROLE_ASSIGN"), 0));
            mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
        }
    }

    @Test void passwordChangeRevokesAccessAndRefreshTokens() throws Exception {
        Fixture f = fixture();
        AuthResponse response = auth.login(new LoginRequest(f.email(), PASSWORD));
        mvc.perform(post("/api/v1/auth/change-password").header("Host", host(f))
                        .header("Authorization", "Bearer " + response.accessToken())
                        .contentType("application/json").content(mapper.writeValueAsString(Map.of(
                                "currentPassword", PASSWORD, "newPassword", "Changed-regression-password-42"))))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/me").header("Host", host(f))
                        .header("Authorization", "Bearer " + response.accessToken()))
                .andExpect(status().isUnauthorized());
        assertThatThrownBy(() -> auth.refresh(new RefreshRequest(response.refreshToken()), host(f)))
                .isInstanceOf(UnauthorizedException.class);
        assertThat(auth.login(new LoginRequest(f.email(), "Changed-regression-password-42")).accessToken()).isNotBlank();
    }

    @Test void failedLoginCountersPersistAndLockoutApplies() {
        Fixture f = fixture();
        for (int attempt = 0; attempt < 5; attempt++) {
            assertThatThrownBy(() -> auth.login(new LoginRequest(f.email(), "incorrect"))).isInstanceOf(UnauthorizedException.class);
        }
        assertThat(jdbc.queryForObject("SELECT locked_until > now() FROM user_credentials WHERE user_id = ?", Boolean.class, f.user())).isTrue();
        assertThatThrownBy(() -> auth.login(new LoginRequest(f.email(), PASSWORD))).isInstanceOf(UnauthorizedException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM login_audit_logs WHERE user_id = ? AND success = false", Integer.class, f.user())).isEqualTo(6);
    }

    @Test void inactiveOrganizationCannotLoginOrCreateRefreshTokens() throws Exception {
        Fixture f = fixture();
        jdbc.update("UPDATE organizations SET status = 'INACTIVE' WHERE id = ?", f.organization());
        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                        .content(mapper.writeValueAsString(Map.of("email", f.email(), "password", PASSWORD))))
                .andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE user_id = ?", Integer.class, f.user())).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM login_audit_logs WHERE user_id = ? AND success = true", Integer.class, f.user())).isZero();
    }

    @Test void simultaneousRefreshCreatesOnlyOneSuccessor() throws Exception {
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
            List<RefreshAttempt> attempts = List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
            assertThat(attempts).filteredOn(RefreshAttempt::succeeded).hasSize(1);
            assertThat(attempts).filteredOn(attempt -> !attempt.succeeded()).hasSize(1);
            assertThat(attempts.stream().filter(attempt -> !attempt.succeeded()).findFirst().orElseThrow().errorCode())
                    .isEqualTo("AUTH_REFRESH_TOKEN_INVALID");
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE user_id = ?", Integer.class, f.user())).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE user_id = ? AND revoked_at IS NULL", Integer.class, f.user())).isEqualTo(1);
    }

    @Test void refreshEndpointRejectsWrongTenantHostWithoutConsumingToken() throws Exception {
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
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE user_id = ? AND revoked_at IS NULL",
                Integer.class, cityCare.user())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE token_hash = ? AND revoked_at IS NULL",
                Integer.class, tokenHash)).isEqualTo(1);

        mvc.perform(post("/api/v1/auth/refresh").header("Host", host(cityCare))
                        .contentType("application/json")
                        .content(mapper.writeValueAsString(Map.of("refreshToken", login.refreshToken()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("data.accessToken").isNotEmpty());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE user_id = ?", Integer.class,
                cityCare.user())).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE user_id = ? AND revoked_at IS NULL",
                Integer.class, cityCare.user())).isEqualTo(1);
    }

    @Test void logoutCannotRevokeAnotherUsersTokenAndRevokesOwnSession() throws Exception {
        Fixture first = fixture();
        Fixture second = fixture();
        assertTenantHostResolves(first);
        assertTenantHostResolves(second);
        AuthResponse a = auth.login(new LoginRequest(first.email(), PASSWORD));
        AuthResponse anotherSession = auth.login(new LoginRequest(first.email(), PASSWORD));
        AuthResponse b = auth.login(new LoginRequest(second.email(), PASSWORD));
        assertThatThrownBy(() -> auth.logout(first.user(), new LogoutRequest(b.refreshToken()))).isInstanceOf(UnauthorizedException.class);
        assertThat(auth.refresh(new RefreshRequest(b.refreshToken()), host(second)).accessToken()).isNotBlank();
        auth.logout(first.user(), new LogoutRequest(a.refreshToken()));
        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + a.accessToken())).andExpect(status().isUnauthorized());
        assertThat(auth.refresh(new RefreshRequest(anotherSession.refreshToken()), host(first)).accessToken()).isNotBlank();
    }

    @Test void duplicateEmailRequiresExplicitOrganization() {
        Fixture first = fixture();
        Fixture second = fixture();
        jdbc.update("UPDATE users SET email = ? WHERE id = ?", first.email(), second.user());
        assertThatThrownBy(() -> auth.login(new LoginRequest(first.email(), PASSWORD))).isInstanceOf(UnauthorizedException.class);
        assertThat(auth.login(new LoginRequest(first.email(), PASSWORD, second.organization())).user().id()).isEqualTo(second.user());
    }

    @Test void labApiEnforcesBranchFeatureAndExpiryOnEveryRequest() throws Exception {
        Fixture f = fixture();
        String token = auth.login(new LoginRequest(f.email(), PASSWORD)).accessToken();
        mvc.perform(get("/api/v1/lab-orders").header("Host", host(f))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("error.code").value("FEATURE_NOT_ENABLED"));
        UUID plan = UUID.randomUUID(), feature = UUID.randomUUID(), subscription = UUID.randomUUID();
        jdbc.update("INSERT INTO plans (id,name,code,billing_cycle,price,currency_code,trial_days,status,created_at,updated_at) VALUES (?, 'Test plan', ?, 'MONTHLY', 100, 'INR', 7, 'ACTIVE',now(),now())", plan, plan.toString());
        jdbc.update("INSERT INTO features (id,code,name,status,created_at,updated_at) VALUES (?, 'LAB_ENABLED','Laboratory','ACTIVE',now(),now()) ON CONFLICT (code) DO NOTHING", feature);
        feature = jdbc.queryForObject("SELECT id FROM features WHERE code='LAB_ENABLED'", UUID.class);
        jdbc.update("INSERT INTO plan_features (id,plan_id,feature_id,enabled,created_at,updated_at) VALUES (?, ?, ?, true,now(),now())", UUID.randomUUID(), plan, feature);
        String subscriptionCode = "SUB-TEST-" + subscription.toString().substring(0, 8);
        jdbc.update("INSERT INTO subscriptions (id,organization_id,branch_id,plan_id,code,status,start_at,current_period_end,price_snapshot,currency_code,created_at,updated_at) VALUES (?, ?, ?, ?, ?, 'ACTIVE',now() - interval '1 day',now() + interval '1 day',100,'INR',now(),now())", subscription, f.organization(), f.branch(), plan, subscriptionCode);
        mvc.perform(get("/api/v1/lab-orders").header("Host", host(f))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        jdbc.update("UPDATE subscriptions SET current_period_end = now() - interval '1 second' WHERE id = ?", subscription);
        mvc.perform(get("/api/v1/lab-orders").header("Host", host(f))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("error.code").value("FEATURE_NOT_ENABLED"));
    }

    @Test void mfaEndpointsFailClosedWhenFeatureDisabled() throws Exception {
        Fixture f = fixture();
        String token = auth.login(new LoginRequest(f.email(), PASSWORD)).accessToken();
        mvc.perform(post("/api/v1/auth/mfa/setup").header("Host", host(f))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("error.code").value("MFA_DISABLED"));
        mvc.perform(post("/api/v1/auth/mfa/enable").header("Host", host(f))
                        .header("Authorization", "Bearer " + token)
                        .contentType("application/json").content(mapper.writeValueAsString(Map.of("code", "123456"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("error.code").value("MFA_DISABLED"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_mfa", Integer.class)).isZero();
    }

    private Fixture fixture() {
        UUID organization = UUID.randomUUID(), branch = UUID.randomUUID();
        UUID user = UUID.randomUUID(), role = UUID.randomUUID(), permission = UUID.randomUUID();
        String email = user + "@example.test";
        String slug = organization.toString().replace("-", "");
        jdbc.update("INSERT INTO organizations (id,name,code,slug,email,timezone,currency_code,status,created_at,updated_at) VALUES (?, 'Hospital', ?, ?, ?, 'UTC','INR','ACTIVE',now(),now())", organization, organization.toString(), slug, email);
        jdbc.update("INSERT INTO hospital_urls (id,organization_id,url_slug,full_url,status,reserved_at,activated_at,created_at,updated_at) VALUES (?, ?, ?, ?, 'ACTIVE',now(),now(),now(),now())",
                UUID.randomUUID(), organization, slug, "http://" + slug + ".localhost:5173");
        jdbc.update("INSERT INTO branches (id,organization_id,name,code,timezone,status,created_at,updated_at) VALUES (?, ?, 'Branch', ?, 'UTC','ACTIVE',now(),now())", branch, organization, branch.toString());
        jdbc.update("INSERT INTO users (id,organization_id,first_name,last_name,email,status,account_status,created_at,updated_at) VALUES (?, ?, 'Test','User',?,'ACTIVE','ACTIVE',now(),now())", user, organization, email);
        jdbc.update("INSERT INTO user_credentials (id,user_id,password_hash,failed_attempts,password_changed_at,must_change_password,created_at,updated_at) VALUES (?, ?, ?, 0,now(),false,now(),now())", UUID.randomUUID(), user, encoder.encode(PASSWORD));
        jdbc.update("INSERT INTO user_branches (id,user_id,organization_id,branch_id,status,assigned_at,assigned_by) VALUES (?, ?, ?, ?, 'ACTIVE',now(),?)", UUID.randomUUID(), user, organization, branch, user);
        jdbc.update("INSERT INTO roles (id,organization_id,code,name,scope_type,system_role,status,created_at,updated_at) VALUES (?, ?, 'DOCTOR','Doctor','ORGANIZATION',false,'ACTIVE',now(),now())", role, organization);
        jdbc.update("INSERT INTO permissions (id,code,name,module,action,status,created_at) VALUES (?, 'OPD_VIEW','View OPD','OPD','VIEW','ACTIVE',now()) ON CONFLICT (code) DO NOTHING", permission);
        permission = jdbc.queryForObject("SELECT id FROM permissions WHERE code='OPD_VIEW'", UUID.class);
        jdbc.update("INSERT INTO role_permissions (id,role_id,permission_id,created_at) VALUES (?, ?, ?, now())", UUID.randomUUID(), role, permission);
        jdbc.update("INSERT INTO user_roles (id,user_id,role_id,organization_id,branch_id,status,assigned_at,assigned_by) VALUES (?, ?, ?, ?, ?, 'ACTIVE',now(),?)", UUID.randomUUID(), user, role, organization, branch, user);
        Fixture fixture = new Fixture(organization, branch, user, role, email, slug);
        assertThat(environment.getProperty("hms.tenant.base-domain")).isEqualTo("localhost");
        assertTenantHostResolves(fixture);
        return fixture;
    }

    @Test void branchSelectionIssuesValidatedTokenAndMeReflectsItsSelectedScope() throws Exception {
        Fixture f = fixture();
        UUID secondBranch = UUID.randomUUID();
        jdbc.update("INSERT INTO branches (id,organization_id,name,code,timezone,status,created_at,updated_at) VALUES (?, ?, 'Second branch', ?, 'UTC','ACTIVE',now(),now())", secondBranch, f.organization(), secondBranch.toString());
        jdbc.update("INSERT INTO user_branches (id,user_id,organization_id,branch_id,status,assigned_at,assigned_by) VALUES (?, ?, ?, ?, 'ACTIVE',now(),?)", UUID.randomUUID(), f.user(), f.organization(), secondBranch, f.user());
        String original = auth.login(new LoginRequest(f.email(), PASSWORD)).accessToken();
        var result = mvc.perform(post("/api/v1/me/branches/{id}/select", secondBranch).header("Host", host(f))
                        .header("Authorization", "Bearer " + original))
                .andExpect(status().isOk()).andExpect(jsonPath("data.id").value(secondBranch.toString())).andReturn();
        String selected = mapper.readTree(result.getResponse().getContentAsString()).path("data").path("accessToken").asText();
        mvc.perform(get("/api/v1/me").header("Host", host(f)).header("Authorization", "Bearer " + selected))
                .andExpect(status().isOk()).andExpect(jsonPath("data.branchId").value(secondBranch.toString()))
                .andExpect(jsonPath("data.permissions").isEmpty());
        mvc.perform(post("/api/v1/me/branches/{id}/select", UUID.randomUUID()).header("Host", host(f))
                        .header("Authorization", "Bearer " + selected))
                .andExpect(status().isForbidden());
    }

    @Test void passwordResetFlowReplacesPasswordRevokesSessionsAndRendersTemplate() throws Exception {
        Fixture f = fixture();
        AuthResponse response = auth.login(new LoginRequest(f.email(), PASSWORD));
        mvc.perform(post("/api/v1/auth/forgot-password").contentType("application/json")
                        .content(mapper.writeValueAsString(Map.of("email", f.email()))))
                .andExpect(status().isOk());
        String tokenHash = jdbc.queryForObject(
                "SELECT token_hash FROM password_reset_tokens WHERE user_id = ?", String.class, f.user());
        assertThat(tokenHash).hasSize(64);
        String body = jdbc.queryForObject(
                "SELECT body FROM notifications WHERE event_type = 'PASSWORD_RESET_REQUEST' ORDER BY created_at DESC LIMIT 1",
                String.class);
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(body);
        assertThat(matcher.find()).isTrue();
        String raw = matcher.group(1);
        assertThat(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(raw.getBytes(StandardCharsets.UTF_8)))).isEqualTo(tokenHash);
        mvc.perform(post("/api/v1/auth/reset-password").contentType("application/json")
                        .content(mapper.writeValueAsString(Map.of("token", raw, "newPassword", "New-regression-password-42"))))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + response.accessToken()))
                .andExpect(status().isUnauthorized());
        assertThatThrownBy(() -> auth.refresh(new RefreshRequest(response.refreshToken()), host(f)))
                .isInstanceOf(UnauthorizedException.class);
        assertThat(jdbc.queryForObject(
                "SELECT consumed_at IS NOT NULL FROM password_reset_tokens WHERE user_id = ?", Boolean.class, f.user()))
                .isTrue();
        assertThat(auth.login(new LoginRequest(f.email(), "New-regression-password-42")).accessToken()).isNotBlank();
        assertThatThrownBy(() -> auth.login(new LoginRequest(f.email(), PASSWORD)))
                .isInstanceOf(UnauthorizedException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM login_audit_logs WHERE user_id = ? AND event_type = 'PASSWORD_RESET' AND success = true",
                Integer.class, f.user())).isEqualTo(1);
    }

    @Test void hospitalOtpResetIsTenantScopedSingleUseAndRevokesExistingSession() throws Exception {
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
        java.util.regex.Matcher code = java.util.regex.Pattern.compile("code is ([0-9]{6})").matcher(emailBody);
        assertThat(code.find()).isTrue();
        String otp = code.group(1);
        mvc.perform(post("/api/v1/auth/forgot-password").header("Host", host(hospital))
                        .contentType("application/json").content(request))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM password_reset_tokens WHERE user_id = ? AND otp_hash IS NOT NULL",
                Integer.class, hospital.user())).isEqualTo(1);
        String wrongOtp = otp.equals("000000") ? "000001" : "000000";
        mvc.perform(post("/api/v1/auth/verify-reset-otp").header("Host", host(hospital))
                        .contentType("application/json")
                        .content(mapper.writeValueAsString(Map.of("email", hospital.email(), "otp", wrongOtp))))
                .andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT otp_attempts FROM password_reset_tokens WHERE user_id = ? AND otp_hash IS NOT NULL",
                Integer.class, hospital.user())).isEqualTo(1);
        String verify = mapper.writeValueAsString(Map.of("email", hospital.email(), "otp", otp));
        mvc.perform(post("/api/v1/auth/verify-reset-otp").header("Host", host(anotherHospital))
                        .contentType("application/json").content(verify))
                .andExpect(status().isBadRequest());
        String verificationResponse = mvc.perform(post("/api/v1/auth/verify-reset-otp").header("Host", host(hospital))
                        .contentType("application/json").content(verify))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String resetToken = mapper.readTree(verificationResponse).path("data").path("resetToken").asText();
        assertThat(resetToken).isNotBlank();
        mvc.perform(post("/api/v1/auth/verify-reset-otp").header("Host", host(hospital))
                        .contentType("application/json").content(verify))
                .andExpect(status().isBadRequest());
        String reset = mapper.writeValueAsString(Map.of("token", resetToken, "newPassword", "Changed-regression-password-42"));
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
        assertThat(auth.login(new LoginRequest(hospital.email(), "Changed-regression-password-42")).accessToken()).isNotBlank();
    }

    @Test void forgotPasswordNeverEnumeratesAccountsOrCreatesTokensForUnknownEmail() throws Exception {
        String email = "nobody-" + UUID.randomUUID() + "@example.test";
        int tokensBefore = Objects.requireNonNull(
                jdbc.queryForObject("SELECT count(*) FROM password_reset_tokens", Integer.class),
                "Password-reset token count query returned null");
        // Scope the audit assertion to this test's own delta: the shared integration database may
        // already hold ACCOUNT_NOT_FOUND rows from earlier tests, so an absolute count is not
        // idempotent across repeated or reordered executions.
        int auditBefore = Objects.requireNonNull(jdbc.queryForObject(
                "SELECT count(*) FROM login_audit_logs WHERE event_type = 'PASSWORD_RESET_REQUEST'"
                        + " AND success = false AND failure_reason = 'ACCOUNT_NOT_FOUND'", Integer.class),
                "Login-audit count query returned null");
        mvc.perform(post("/api/v1/auth/forgot-password").contentType("application/json")
                        .content(mapper.writeValueAsString(Map.of("email", email))))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM password_reset_tokens", Integer.class))
                .isEqualTo(tokensBefore);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM login_audit_logs WHERE event_type = 'PASSWORD_RESET_REQUEST'"
                + " AND success = false AND failure_reason = 'ACCOUNT_NOT_FOUND'", Integer.class))
                .isEqualTo(auditBefore + 1);
    }

    @Test void activeSessionsCanBeListedAndRevokedIndividually() throws Exception {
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

    @Test void logoutAllRevokesEverySessionAndAllAccessTokens() throws Exception {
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
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE user_id = ? AND revoked_at IS NULL",
                Integer.class, f.user())).isZero();
    }

    private record Fixture(UUID organization, UUID branch, UUID user, UUID role, String email, String slug) { }

    private record RefreshAttempt(boolean succeeded, String errorCode) { }

    private static String host(Fixture fixture) { return fixture.slug() + ".localhost"; }

    private void assertTenantHostResolves(Fixture fixture) {
        var resolution = tenantHostResolver.classify(host(fixture));
        assertThat(resolution.type()).isEqualTo(TenantHostResolver.HostType.TENANT);
        assertThat(resolution.organizationId()).isEqualTo(fixture.organization());
    }
}

