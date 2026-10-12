package com.hms.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hms.common.exception.UnauthorizedException;
import com.hms.common.security.JwtAccessTokenClaims;
import com.hms.common.security.JwtAccessTokenService;
import com.hms.testing.PostgresTestDatabase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=validate", "logging.level.root=WARN"})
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
    private static final String PASSWORD = "Regression-only-password-42";

    @Test void loginUsesHashedCredentialsAndRefreshTokensAndCurrentPermissions() throws Exception {
        Fixture f = fixture();
        AuthResponse response = auth.login(new LoginRequest(f.email(), PASSWORD));
        assertThat(response.permissions()).contains("OPD_VIEW");
        assertThat(jdbc.queryForObject("SELECT token_hash FROM refresh_tokens WHERE user_id = ?", String.class, f.user()))
                .hasSize(64).isNotEqualTo(response.refreshToken());
        assertThat(jdbc.queryForObject("SELECT password_hash FROM user_credentials WHERE user_id = ?", String.class, f.user()))
                .isNotEqualTo(PASSWORD);
        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + response.accessToken()))
                .andExpect(status().isOk()).andExpect(jsonPath("data.id").value(f.user().toString()));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM login_audit_logs WHERE user_id = ? AND success = true", Integer.class, f.user()))
                .isEqualTo(1);
    }

    @Test void disabledRoleLosesItsPermissionsImmediatelyEvenWithExistingJwt() throws Exception {
        Fixture f = fixture();
        AuthResponse response = auth.login(new LoginRequest(f.email(), PASSWORD));
        jdbc.update("UPDATE roles SET status = 'INACTIVE' WHERE id = ?", f.role());
        mvc.perform(get("/api/v1/me/permissions").header("Authorization", "Bearer " + response.accessToken()))
                .andExpect(status().isOk()).andExpect(jsonPath("data").isEmpty());
        mvc.perform(post("/api/v1/clinical-notes/{id}/finalize", UUID.randomUUID())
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
                    f.company().toString(), organization, f.branch().toString(), List.of("SUPER_ADMIN"), List.of("ROLE_ASSIGN"), 0));
            mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
        }
    }

    @Test void passwordChangeRevokesAccessAndRefreshTokens() throws Exception {
        Fixture f = fixture();
        AuthResponse response = auth.login(new LoginRequest(f.email(), PASSWORD));
        mvc.perform(post("/api/v1/auth/change-password").header("Authorization", "Bearer " + response.accessToken())
                        .contentType("application/json").content(mapper.writeValueAsString(Map.of(
                                "currentPassword", PASSWORD, "newPassword", "Changed-regression-password-42"))))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + response.accessToken())).andExpect(status().isUnauthorized());
        assertThatThrownBy(() -> auth.refresh(new RefreshRequest(response.refreshToken()))).isInstanceOf(UnauthorizedException.class);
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
        Callable<Boolean> rotate = () -> {
            start.await(10, TimeUnit.SECONDS);
            try { auth.refresh(new RefreshRequest(refresh)); return true; }
            catch (UnauthorizedException expected) { return false; }
        };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(rotate);
            var second = pool.submit(rotate);
            start.countDown();
            assertThat(List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE user_id = ?", Integer.class, f.user())).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE user_id = ? AND revoked_at IS NULL", Integer.class, f.user())).isEqualTo(1);
    }

    @Test void logoutCannotRevokeAnotherUsersTokenAndRevokesOwnSession() throws Exception {
        Fixture first = fixture();
        Fixture second = fixture();
        AuthResponse a = auth.login(new LoginRequest(first.email(), PASSWORD));
        AuthResponse b = auth.login(new LoginRequest(second.email(), PASSWORD));
        assertThatThrownBy(() -> auth.logout(first.user(), new LogoutRequest(b.refreshToken()))).isInstanceOf(UnauthorizedException.class);
        assertThat(auth.refresh(new RefreshRequest(b.refreshToken())).accessToken()).isNotBlank();
        auth.logout(first.user(), new LogoutRequest(a.refreshToken()));
        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + a.accessToken())).andExpect(status().isUnauthorized());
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
        mvc.perform(get("/api/v1/lab-orders").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("error.code").value("FEATURE_NOT_ENABLED"));
        UUID plan = UUID.randomUUID(), feature = UUID.randomUUID(), subscription = UUID.randomUUID();
        jdbc.update("INSERT INTO plans (id,company_id,name,code,billing_cycle,price,currency_code,trial_days,status,created_at,updated_at) VALUES (?, ?, 'Test plan', ?, 'MONTHLY', 100, 'INR', 7, 'ACTIVE',now(),now())", plan, f.company(), plan.toString());
        jdbc.update("INSERT INTO features (id,code,name,status,created_at,updated_at) VALUES (?, 'LAB_ENABLED','Laboratory','ACTIVE',now(),now()) ON CONFLICT (code) DO NOTHING", feature);
        feature = jdbc.queryForObject("SELECT id FROM features WHERE code='LAB_ENABLED'", UUID.class);
        jdbc.update("INSERT INTO plan_features (id,plan_id,feature_id,enabled,created_at,updated_at) VALUES (?, ?, ?, true,now(),now())", UUID.randomUUID(), plan, feature);
        jdbc.update("INSERT INTO subscriptions (id,organization_id,branch_id,plan_id,status,start_at,current_period_end,price_snapshot,currency_code,created_at,updated_at) VALUES (?, ?, ?, ?, 'ACTIVE',now() - interval '1 day',now() + interval '1 day',100,'INR',now(),now())", subscription, f.organization(), f.branch(), plan);
        mvc.perform(get("/api/v1/lab-orders").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        jdbc.update("UPDATE subscriptions SET current_period_end = now() - interval '1 second' WHERE id = ?", subscription);
        mvc.perform(get("/api/v1/lab-orders").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("error.code").value("FEATURE_NOT_ENABLED"));
    }

    private Fixture fixture() {
        UUID company = UUID.randomUUID(), organization = UUID.randomUUID(), branch = UUID.randomUUID();
        UUID user = UUID.randomUUID(), role = UUID.randomUUID(), permission = UUID.randomUUID();
        String email = user + "@example.test";
        jdbc.update("INSERT INTO companies (id,name,code,email,timezone,currency_code,status,created_at,updated_at) VALUES (?, 'Security test', ?, ?, 'UTC','INR','ACTIVE',now(),now())", company, company.toString(), email);
        jdbc.update("INSERT INTO organizations (id,company_id,name,code,email,timezone,currency_code,status,created_at,updated_at) VALUES (?, ?, 'Hospital', ?, ?, 'UTC','INR','ACTIVE',now(),now())", organization, company, organization.toString(), email);
        jdbc.update("INSERT INTO branches (id,organization_id,name,code,timezone,status,created_at,updated_at) VALUES (?, ?, 'Branch', ?, 'UTC','ACTIVE',now(),now())", branch, organization, branch.toString());
        jdbc.update("INSERT INTO users (id,organization_id,first_name,last_name,email,status,created_at,updated_at) VALUES (?, ?, 'Test','User',?,'ACTIVE',now(),now())", user, organization, email);
        jdbc.update("INSERT INTO user_credentials (id,user_id,password_hash,failed_attempts,password_changed_at,must_change_password,created_at,updated_at) VALUES (?, ?, ?, 0,now(),false,now(),now())", UUID.randomUUID(), user, encoder.encode(PASSWORD));
        jdbc.update("INSERT INTO user_branches (id,user_id,organization_id,branch_id,status,assigned_at,assigned_by) VALUES (?, ?, ?, ?, 'ACTIVE',now(),?)", UUID.randomUUID(), user, organization, branch, user);
        jdbc.update("INSERT INTO roles (id,organization_id,code,name,scope_type,system_role,status,created_at,updated_at) VALUES (?, ?, 'DOCTOR','Doctor','ORGANIZATION',false,'ACTIVE',now(),now())", role, organization);
        jdbc.update("INSERT INTO permissions (id,code,name,module,action,status,created_at) VALUES (?, 'OPD_VIEW','View OPD','OPD','VIEW','ACTIVE',now()) ON CONFLICT (code) DO NOTHING", permission);
        permission = jdbc.queryForObject("SELECT id FROM permissions WHERE code='OPD_VIEW'", UUID.class);
        jdbc.update("INSERT INTO role_permissions (id,role_id,permission_id,created_at) VALUES (?, ?, ?, now())", UUID.randomUUID(), role, permission);
        jdbc.update("INSERT INTO user_roles (id,user_id,role_id,organization_id,branch_id,status,assigned_at,assigned_by) VALUES (?, ?, ?, ?, ?, 'ACTIVE',now(),?)", UUID.randomUUID(), user, role, organization, branch, user);
        return new Fixture(company, organization, branch, user, role, email);
    }

    @Test void branchSelectionIssuesValidatedTokenAndMeReflectsItsSelectedScope() throws Exception {
        Fixture f = fixture();
        UUID secondBranch = UUID.randomUUID();
        jdbc.update("INSERT INTO branches (id,organization_id,name,code,timezone,status,created_at,updated_at) VALUES (?, ?, 'Second branch', ?, 'UTC','ACTIVE',now(),now())", secondBranch, f.organization(), secondBranch.toString());
        jdbc.update("INSERT INTO user_branches (id,user_id,organization_id,branch_id,status,assigned_at,assigned_by) VALUES (?, ?, ?, ?, 'ACTIVE',now(),?)", UUID.randomUUID(), f.user(), f.organization(), secondBranch, f.user());
        String original = auth.login(new LoginRequest(f.email(), PASSWORD)).accessToken();
        var result = mvc.perform(post("/api/v1/me/branches/{id}/select", secondBranch).header("Authorization", "Bearer " + original))
                .andExpect(status().isOk()).andExpect(jsonPath("data.id").value(secondBranch.toString())).andReturn();
        String selected = mapper.readTree(result.getResponse().getContentAsString()).path("data").path("accessToken").asText();
        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + selected))
                .andExpect(status().isOk()).andExpect(jsonPath("data.branchId").value(secondBranch.toString()))
                .andExpect(jsonPath("data.permissions").isEmpty());
        mvc.perform(post("/api/v1/me/branches/{id}/select", UUID.randomUUID()).header("Authorization", "Bearer " + selected))
                .andExpect(status().isForbidden());
    }

    private record Fixture(UUID company, UUID organization, UUID branch, UUID user, UUID role, String email) { }
}
