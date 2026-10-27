package com.hms.modules.invitation;

import com.hms.testing.PostgresTestDatabase;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hms.modules.invitation.dto.request.InvitationAcceptRequest;
import com.hms.modules.invitation.service.HospitalOwnerInvitationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Combined FLOW-01 (platform super administrator onboards a hospital: company, organization,
 * branches, subscription, owner invitation) and FLOW-02 (owner accepts, provisions its
 * administrators, administrators provision branch-scoped staff) end-to-end exercise through the
 * real REST controllers against a disposable PostgreSQL database.
 *
 * <p>Covers the documented negatives as well: tenant isolation, branch isolation, RBAC,
 * invitation expiry, single-use tokens and concurrent acceptance.</p>
 */
@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=validate", "logging.level.root=WARN"})
@AutoConfigureMockMvc
@EnabledIf("databaseAvailable")
class Flow01Flow02EndToEndIntegrationTests {

    static boolean databaseAvailable() { return PostgresTestDatabase.available(); }
    @DynamicPropertySource static void database(DynamicPropertyRegistry properties) { PostgresTestDatabase.configure(properties); }

    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired PasswordEncoder encoder;
    @Autowired HospitalOwnerInvitationService invitationService;

    private static final String PASSWORD = "Regression-only-password-42";
    private static final Pattern TOKEN = Pattern.compile("token=([A-Za-z0-9_-]+)");

    // ---------------------------------------------------------------- FLOW-01: platform onboarding

    @Test void platformAdministratorOnboardsHospitalAndIssuesOwnerInvitation() throws Exception {
        Env env = onboardHospital(2);

        // The platform administrator operates strictly through its own company context.
        JsonNode company = okData(getJson("/api/v1/companies/current", env.platformToken()));
        assertThat(company.path("id").asText()).isEqualTo(env.company().toString());

        // Organization-wide subscription: no branch pinned, so it applies to every branch.
        JsonNode subscription = created(postJson("/api/v1/subscriptions", env.platformToken(),
                body("organizationId", env.organization(), "planId", env.planId(),
                        "status", "ACTIVE", "currentPeriodEnd", Instant.now().plus(30, ChronoUnit.DAYS).toString())));
        assertThat(subscription.path("branchId").isNull()).isTrue();
        assertThat(subscription.path("organizationId").asText()).isEqualTo(env.organization().toString());

        // Owner invitation is issued for the organization with no branch pinning.
        JsonNode invitation = created(postJson("/api/v1/invitations", env.platformToken(),
                body("organizationId", env.organization(), "email", env.ownerEmail())));
        assertThat(invitation.path("roleCode").asText()).isEqualTo("HOSPITAL_OWNER");
        assertThat(invitation.path("branchId").isNull()).isTrue();
        assertThat(invitation.path("status").asText()).isEqualTo("PENDING");
        assertThat(invitation.path("inviteUrl").asText()).contains("type=owner");
        String rawToken = tokenFrom(invitation.path("inviteUrl").asText());

        // The public validation endpoint previews the invitation without leaking the token.
        JsonNode preview = okData(getJson("/api/v1/invitations/validate", null, "token", rawToken));
        assertThat(preview.path("valid").asBoolean()).isTrue();
        assertThat(preview.path("roleCode").asText()).isEqualTo("HOSPITAL_OWNER");
        assertThat(preview.path("organizationId").asText()).isEqualTo(env.organization().toString());
        assertThat(preview.path("branchId").isNull()).isTrue();

        // The invitation is delivered through the notification pipeline (no raw token persisted).
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM notifications WHERE event_type = 'HOSPITAL_OWNER_INVITATION' AND recipient = ?",
                Integer.class, env.ownerEmail())).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT token_hash FROM hospital_owner_invitations WHERE id = ?", String.class,
                UUID.fromString(invitation.path("id").asText()))).hasSize(64);
    }

    // ------------------------------------------------- FLOW-02: owner accepts and provisions admins

    @Test void ownerAcceptsInvitationClaimsAllBranchesThenInvitesBranchPinnedAdministrators() throws Exception {
        Env env = onboardHospital(2);
        JsonNode ownerInvite = created(postJson("/api/v1/invitations", env.platformToken(),
                body("organizationId", env.organization(), "email", env.ownerEmail())));
        UUID ownerUser = accept(ownerInvite, env.ownerEmail());

        // The owner is organization-wide: one role assignment (unbranched) but every active branch.
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM user_branches WHERE user_id = ? AND status = 'ACTIVE'", Integer.class, ownerUser))
                .isEqualTo(2);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM user_roles WHERE user_id = ? AND status = 'ACTIVE'", Integer.class, ownerUser))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT branch_id IS NULL FROM user_roles WHERE user_id = ? AND status = 'ACTIVE'", Boolean.class, ownerUser))
                .isTrue();

        String ownerToken = login(env.ownerEmail());
        JsonNode me = okData(getJson("/api/v1/me", ownerToken));
        assertThat(strings(me.path("roles"))).contains("HOSPITAL_OWNER");
        // FIX-01: the owner holds the enforced AUDIT_VIEW permission (not the legacy AUDIT_READ).
        assertThat(strings(me.path("permissions"))).contains("USER_CREATE", "USER_VIEW", "AUDIT_VIEW")
                .doesNotContain("AUDIT_READ");
        // FIX-01: the owner may query the organization audit log.
        okData(getJson("/api/v1/audit-logs", ownerToken, "page", "0", "size", "5"));

        // A hospital owner cannot invite anything other than a branch-pinned administrator.
        postJson("/api/v1/invitations", ownerToken,
                body("organizationId", env.organization(), "email", "doctor-" + UUID.randomUUID() + "@example.test",
                        "roleCode", "DOCTOR"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("error.code").value("INVITATION_ROLE_FORBIDDEN"));
        postJson("/api/v1/invitations", ownerToken,
                body("organizationId", env.organization(), "email", "admin-nobranch-" + UUID.randomUUID() + "@example.test",
                        "roleCode", "HOSPITAL_ADMIN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("error.code").value("INVITATION_BRANCH_REQUIRED"));

        // Owner invites one administrator for branch A only.
        String adminEmail = "admin-" + UUID.randomUUID() + "@example.test";
        JsonNode adminInvite = created(postJson("/api/v1/invitations", ownerToken,
                body("organizationId", env.organization(), "email", adminEmail,
                        "roleCode", "HOSPITAL_ADMIN", "branchId", env.branchA())));
        assertThat(adminInvite.path("branchId").asText()).isEqualTo(env.branchA().toString());

        JsonNode adminPreview = okData(getJson("/api/v1/invitations/validate", null,
                "token", tokenFrom(adminInvite.path("inviteUrl").asText())));
        assertThat(adminPreview.path("roleCode").asText()).isEqualTo("HOSPITAL_ADMIN");
        assertThat(adminPreview.path("branchId").asText()).isEqualTo(env.branchA().toString());

        UUID adminUser = accept(adminInvite, adminEmail);
        // The administrator is scoped strictly to the single branch its invitation was pinned to.
        assertThat(jdbc.queryForList(
                "SELECT branch_id FROM user_branches WHERE user_id = ? AND status = 'ACTIVE'", UUID.class, adminUser))
                .containsExactly(env.branchA());
        assertThat(jdbc.queryForObject(
                "SELECT branch_id IS NULL FROM user_roles WHERE user_id = ? AND status = 'ACTIVE'", Boolean.class, adminUser))
                .isTrue();

        String adminToken = login(adminEmail);
        JsonNode adminMe = okData(getJson("/api/v1/me", adminToken));
        assertThat(strings(adminMe.path("roles"))).containsExactly("HOSPITAL_ADMIN");
        assertThat(strings(adminMe.path("permissions"))).contains("USER_CREATE", "USER_VIEW")
                .doesNotContain("AUDIT_READ", "AUDIT_VIEW");
        assertThat(okData(getJson("/api/v1/me/branches", adminToken)).size()).isEqualTo(1);
        // FIX-01: the administrator is denied the organization audit log.
        mvc.perform(get("/api/v1/audit-logs").header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("error.code").value("ACCESS_DENIED"));
    }

    // --------------------------------------------- FLOW-02: branch-scoped staff + isolation guards

    @Test void administratorProvisionsBranchScopedStaffAndIsolationGuardsHold() throws Exception {
        Env env = onboardHospital(2);
        String adminToken = provisionAdministrator(env, env.branchA());
        String ownerToken = login(env.ownerEmail());

        // Explicit branch target within the administrator's scope succeeds.
        String doctorEmail = "doctor-" + UUID.randomUUID() + "@example.test";
        JsonNode doctor = created(postJson("/api/v1/users", adminToken,
                body("firstName", "Devi", "lastName", "Doctor", "email", doctorEmail,
                        "password", PASSWORD, "status", "ACTIVE", "roleCode", "DOCTOR", "branchId", env.branchA())));
        assertThat(doctor.path("roles").get(0).path("code").asText()).isEqualTo("DOCTOR");

        // Omitting the branch defaults the staff account to the administrator's own branch.
        String receptionistEmail = "reception-" + UUID.randomUUID() + "@example.test";
        JsonNode receptionist = created(postJson("/api/v1/users", adminToken,
                body("firstName", "Rita", "lastName", "Front", "email", receptionistEmail,
                        "password", PASSWORD, "status", "ACTIVE", "roleCode", "RECEPTIONIST")));
        UUID receptionistId = UUID.fromString(receptionist.path("id").asText());
        assertThat(jdbc.queryForList(
                "SELECT branch_id FROM user_branches WHERE user_id = ? AND status = 'ACTIVE'", UUID.class, receptionistId))
                .containsExactly(env.branchA());

        // Cross-branch staff creation is rejected for a branch-scoped administrator.
        postJson("/api/v1/users", adminToken,
                body("firstName", "Wrong", "lastName", "Branch", "email", "wrong-" + UUID.randomUUID() + "@example.test",
                        "password", PASSWORD, "status", "ACTIVE", "roleCode", "DOCTOR", "branchId", env.branchB()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("error.code").value("BRANCH_ACCESS_DENIED"));

        // Privileged roles can never be granted through staff creation.
        postJson("/api/v1/users", adminToken,
                body("firstName", "Escalate", "lastName", "Attempt", "email", "esc-" + UUID.randomUUID() + "@example.test",
                        "password", PASSWORD, "status", "ACTIVE", "roleCode", "HOSPITAL_OWNER", "branchId", env.branchA()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("error.code").value("ROLE_ASSIGN_FORBIDDEN"));

        // The administrator's directory only ever exposes accounts inside its own branch.
        JsonNode listing = okData(getJson("/api/v1/users", adminToken, "organizationId", env.organization().toString()));
        for (JsonNode user : listing.path("content")) {
            UUID listedId = UUID.fromString(user.path("id").asText());
            assertThat(jdbc.queryForList(
                    "SELECT branch_id FROM user_branches WHERE user_id = ? AND status = 'ACTIVE'", UUID.class, listedId))
                    .contains(env.branchA());
        }
        // A second administrator is pinned to the other branch; the first administrator (pinned to
        // branch A) is denied direct read access to that account.
        UUID otherAdminUser = provisionBranchAdministrator(env, ownerToken, env.branchB());
        mvc.perform(get("/api/v1/users/{id}", otherAdminUser).header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("error.code").value("BRANCH_ACCESS_DENIED"));

        // A freshly provisioned doctor can authenticate and carries only clinical permissions.
        String doctorToken = login(doctorEmail);
        JsonNode doctorMe = okData(getJson("/api/v1/me", doctorToken));
        assertThat(strings(doctorMe.path("roles"))).contains("DOCTOR");
        assertThat(strings(doctorMe.path("permissions"))).contains("OPD_VIEW").doesNotContain("USER_CREATE");
        // A clinical account cannot create users.
        postJson("/api/v1/users", doctorToken,
                body("firstName", "Nope", "lastName", "Nope", "email", "nope-" + UUID.randomUUID() + "@example.test",
                        "password", PASSWORD, "status", "ACTIVE", "roleCode", "DOCTOR", "branchId", env.branchA()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("error.code").value("ACCESS_DENIED"));

        // The owner may not create a second active administrator on the already staffed branch.
        postJson("/api/v1/invitations", ownerToken,
                body("organizationId", env.organization(), "email", "adminb-" + UUID.randomUUID() + "@example.test",
                        "roleCode", "HOSPITAL_ADMIN", "branchId", env.branchB()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("error.code").value("BRANCH_ADMIN_ALREADY_ASSIGNED"));
    }

    // -------------------------------------------------------------------- Tenant isolation negatives

    @Test void crossTenantOperationsAreDeniedByBackendAuthorization() throws Exception {
        Env first = onboardHospital(1);
        Env second = onboardHospital(1);
        JsonNode firstOwner = created(postJson("/api/v1/invitations", first.platformToken(),
                body("organizationId", first.organization(), "email", first.ownerEmail())));
        accept(firstOwner, first.ownerEmail());
        String firstOwnerToken = login(first.ownerEmail());

        // Owner of hospital A cannot invite into hospital B nor read/alter its directory.
        postJson("/api/v1/invitations", firstOwnerToken,
                body("organizationId", second.organization(), "email", "intruder-" + UUID.randomUUID() + "@example.test",
                        "roleCode", "HOSPITAL_ADMIN", "branchId", second.branchA()))
                .andExpect(status().isForbidden());
        postJson("/api/v1/users", firstOwnerToken,
                body("firstName", "Intruder", "lastName", "One", "email", "intruder-" + UUID.randomUUID() + "@example.test",
                        "password", PASSWORD, "status", "ACTIVE", "roleCode", "DOCTOR",
                        "organizationId", second.organization(), "branchId", second.branchA()))
                .andExpect(status().isForbidden());
        // A cross-tenant organizationId is ignored; the listing is scoped to the caller's own
        // organization and never leaks hospital B's directory.
        JsonNode isolated = okData(getJson("/api/v1/users", firstOwnerToken,
                "organizationId", second.organization().toString()));
        for (JsonNode user : isolated.path("content")) {
            assertThat(user.path("organizationId").asText()).isEqualTo(first.organization().toString());
        }

        // An unauthenticated caller cannot reach a protected endpoint.
        mvc.perform(get("/api/v1/users")).andExpect(status().isUnauthorized());
    }

    // --------------------------------------------- Hospital-scoped subscription read authorization

    @Test
    void hospitalOwnerAndAdministratorCanReadTheirOwnSubscriptionsOnly() throws Exception {
        Env env = onboardHospital(1);
        created(postJson("/api/v1/subscriptions", env.platformToken(),
                body("organizationId", env.organization(), "planId", env.planId(),
                        "status", "ACTIVE")));

        JsonNode ownerInvite = created(postJson("/api/v1/invitations", env.platformToken(),
                body("organizationId", env.organization(), "email", env.ownerEmail())));
        accept(ownerInvite, env.ownerEmail());
        String ownerToken = login(env.ownerEmail());

        // The owner may read its own organization's subscriptions.
        JsonNode ownerSubscriptions = okData(getJson("/api/v1/subscriptions", ownerToken,
                "organizationId", env.organization().toString()));
        assertThat(ownerSubscriptions.path("content").size()).isGreaterThanOrEqualTo(1);

        // The administrator may read its own organization's subscriptions.
        String adminEmail = "admin-" + UUID.randomUUID() + "@example.test";
        JsonNode adminInvite = created(postJson("/api/v1/invitations", ownerToken,
                body("organizationId", env.organization(), "email", adminEmail,
                        "roleCode", "HOSPITAL_ADMIN", "branchId", env.branchA())));
        accept(adminInvite, adminEmail);
        String adminToken = login(adminEmail);
        JsonNode adminSubscriptions = okData(getJson("/api/v1/subscriptions", adminToken,
                "organizationId", env.organization().toString()));
        assertThat(adminSubscriptions.path("content").size()).isGreaterThanOrEqualTo(1);

        // A hospital from another tenant may not read them; the cross-tenant organizationId is ignored.
        Env other = onboardHospital(1);
        JsonNode otherOwnerInvite = created(postJson("/api/v1/invitations", other.platformToken(),
                body("organizationId", other.organization(), "email", other.ownerEmail())));
        accept(otherOwnerInvite, other.ownerEmail());
        String otherOwnerToken = login(other.ownerEmail());
        JsonNode crossTenant = okData(getJson("/api/v1/subscriptions", otherOwnerToken,
                "organizationId", env.organization().toString()));
        assertThat(crossTenant.path("content").size()).isZero();
    }

    // --------------------------------------------- Invitation expiry, single use and concurrency

    @Test void invitationTokensAreSingleUseExpireAndAreConcurrencySafe() throws Exception {
        Env env = onboardHospital(1);

        // An unknown token cannot be validated.
        mvc.perform(get("/api/v1/invitations/validate").param("token", "not-a-real-token"))
                .andExpect(status().isNotFound());

        // Email mismatch is rejected.
        String mismatchEmail = "mismatch-" + UUID.randomUUID() + "@example.test";
        JsonNode mismatchInvite = created(postJson("/api/v1/invitations", env.platformToken(),
                body("organizationId", env.organization(), "email", mismatchEmail)));
        mvc.perform(acceptRequest(tokenFrom(mismatchInvite.path("inviteUrl").asText()),
                        "someone-else-" + UUID.randomUUID() + "@example.test"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("error.code").value("INVITATION_EMAIL_MISMATCH"));

        // Expired tokens are surfaced as invalid and cannot be accepted.
        String expiredEmail = "expired-" + UUID.randomUUID() + "@example.test";
        JsonNode expiredInvite = created(postJson("/api/v1/invitations", env.platformToken(),
                body("organizationId", env.organization(), "email", expiredEmail)));
        UUID expiredId = UUID.fromString(expiredInvite.path("id").asText());
        jdbc.update("UPDATE hospital_owner_invitations SET expires_at = now() - interval '1 hour' WHERE id = ?", expiredId);
        String expiredToken = tokenFrom(expiredInvite.path("inviteUrl").asText());
        mvc.perform(acceptRequest(expiredToken, expiredEmail))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("error.code").value("INVITATION_EXPIRED"));
        JsonNode expiredPreview = okData(getJson("/api/v1/invitations/validate", null, "token", expiredToken));
        assertThat(expiredPreview.path("valid").asBoolean()).isFalse();
        assertThat(expiredPreview.path("status").asText()).isEqualTo("EXPIRED");

        // A revoked invitation can no longer be accepted.
        String revokedEmail = "revoked-" + UUID.randomUUID() + "@example.test";
        JsonNode revokedInvite = created(postJson("/api/v1/invitations", env.platformToken(),
                body("organizationId", env.organization(), "email", revokedEmail)));
        UUID revokedId = UUID.fromString(revokedInvite.path("id").asText());
        mvc.perform(post("/api/v1/invitations/{id}/revoke", revokedId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(env.platformToken())))
                .andExpect(status().isOk());
        mvc.perform(acceptRequest(tokenFrom(revokedInvite.path("inviteUrl").asText()), revokedEmail))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("error.code").value("INVITATION_NOT_PENDING"));

        // Single use: the second acceptance of the same token fails.
        String singleEmail = "single-" + UUID.randomUUID() + "@example.test";
        JsonNode singleInvite = created(postJson("/api/v1/invitations", env.platformToken(),
                body("organizationId", env.organization(), "email", singleEmail)));
        accept(singleInvite, singleEmail);
        mvc.perform(acceptRequest(tokenFrom(singleInvite.path("inviteUrl").asText()), singleEmail))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("error.code").value("INVITATION_NOT_PENDING"));

        // Concurrency: two parallel acceptances of the same token cannot both succeed.
        String concurrentEmail = "concurrent-" + UUID.randomUUID() + "@example.test";
        JsonNode concurrentInvite = created(postJson("/api/v1/invitations", env.platformToken(),
                body("organizationId", env.organization(), "email", concurrentEmail)));
        String concurrentToken = tokenFrom(concurrentInvite.path("inviteUrl").asText());
        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> accept = () -> {
            start.await(10, TimeUnit.SECONDS);
            try {
                invitationService.accept(new InvitationAcceptRequest(
                        concurrentToken, concurrentEmail, "Concurrent", null, "Recipient", null, PASSWORD));
                return true;
            } catch (RuntimeException expected) {
                return false;
            }
        };
        List<Boolean> outcomes;
        try (var pool = Executors.newFixedThreadPool(2)) {
            var firstCall = pool.submit(accept);
            var secondCall = pool.submit(accept);
            start.countDown();
            outcomes = List.of(firstCall.get(30, TimeUnit.SECONDS), secondCall.get(30, TimeUnit.SECONDS));
        }
        assertThat(outcomes).containsExactlyInAnyOrder(true, false);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM users WHERE email = ? AND organization_id = ?", Integer.class,
                concurrentEmail, env.organization())).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT status FROM hospital_owner_invitations WHERE id = ?", String.class,
                UUID.fromString(concurrentInvite.path("id").asText()))).isEqualTo("ACCEPTED");
    }

    // ------------------------------------------------------------------------------------ helpers

    private record Env(UUID company, UUID planId, UUID organization, UUID branchA, UUID branchB,
                       UUID superAdmin, String platformEmail, String platformToken, String ownerEmail) { }

    private Env onboardHospital(int branchCount) throws Exception {
        UUID company = UUID.randomUUID();
        UUID superAdmin = UUID.randomUUID();
        UUID role = UUID.randomUUID();
        UUID planId = UUID.randomUUID();
        String platformEmail = "platform-" + superAdmin + "@example.test";
        jdbc.update("INSERT INTO companies (id,name,code,email,timezone,currency_code,status,created_at,updated_at)"
                        + " VALUES (?, 'Platform Holdings', ?, 'ops@platform.test', 'UTC', 'INR', 'ACTIVE', now(), now())",
                company, code(company));
        jdbc.update("INSERT INTO users (id,organization_id,first_name,last_name,email,status,created_at,updated_at)"
                        + " VALUES (?, NULL, 'Platform', 'Administrator', ?, 'ACTIVE', now(), now())",
                superAdmin, platformEmail);
        jdbc.update("INSERT INTO user_credentials (id,user_id,password_hash,failed_attempts,password_changed_at,"
                        + " must_change_password,created_at,updated_at) VALUES (?, ?, ?, 0, now(), false, now(), now())",
                UUID.randomUUID(), superAdmin, encoder.encode(PASSWORD));
        jdbc.update("INSERT INTO roles (id,company_id,organization_id,code,name,scope_type,system_role,status,"
                        + " created_at,updated_at) VALUES (?, ?, NULL, 'SUPER_ADMIN', 'Super Administrator', 'COMPANY',"
                        + " true, 'ACTIVE', now(), now())", role, company);
        jdbc.update("INSERT INTO user_roles (id,user_id,role_id,organization_id,branch_id,status,assigned_at,assigned_by)"
                        + " VALUES (?, ?, ?, NULL, NULL, 'ACTIVE', now(), ?)",
                UUID.randomUUID(), superAdmin, role, superAdmin);
        jdbc.update("INSERT INTO plans (id,company_id,name,code,billing_cycle,price,currency_code,trial_days,status,"
                        + " created_at,updated_at) VALUES (?, ?, 'Standard', ?, 'MONTHLY', 100.0000, 'INR', 0, 'ACTIVE',"
                        + " now(), now())", planId, company, "STD-" + code(company));

        String platformToken = login(platformEmail);
        String hospitalName = "City General Hospital " + company.toString().substring(0, 8);
        UUID organization = UUID.fromString(created(postJson("/api/v1/organizations", platformToken,
                body("companyId", company, "name", hospitalName, "code", code(company),
                        "email", "hospital@example.test", "timezone", "UTC", "currencyCode", "INR", "status", "ACTIVE")))
                .path("id").asText());
        UUID branchA = createBranch(platformToken, organization, "Main Campus");
        UUID branchB = branchCount > 1 ? createBranch(platformToken, organization, "North Campus") : branchA;
        String ownerEmail = "owner-" + UUID.randomUUID() + "@example.test";
        return new Env(company, planId, organization, branchA, branchB, superAdmin,
                platformEmail, platformToken, ownerEmail);
    }

    private UUID createBranch(String token, UUID organization, String name) throws Exception {
        return UUID.fromString(created(postJson("/api/v1/branches", token,
                body("organizationId", organization, "name", name, "code", code(UUID.randomUUID()),
                        "timezone", "UTC", "status", "ACTIVE"))).path("id").asText());
    }

    /** Accepts an owner invitation and provisions an administrator for the given branch. */
    private String provisionAdministrator(Env env, UUID branch) throws Exception {
        JsonNode ownerInvite = created(postJson("/api/v1/invitations", env.platformToken(),
                body("organizationId", env.organization(), "email", env.ownerEmail())));
        accept(ownerInvite, env.ownerEmail());
        String ownerToken = login(env.ownerEmail());
        String adminEmail = "admin-" + UUID.randomUUID() + "@example.test";
        JsonNode adminInvite = created(postJson("/api/v1/invitations", ownerToken,
                body("organizationId", env.organization(), "email", adminEmail,
                        "roleCode", "HOSPITAL_ADMIN", "branchId", branch)));
        accept(adminInvite, adminEmail);
        return login(adminEmail);
    }

    /** Accepts an owner-issued administrator invitation pinned to a specific branch. */
    private UUID provisionBranchAdministrator(Env env, String ownerToken, UUID branch) throws Exception {
        String adminEmail = "admin-" + UUID.randomUUID() + "@example.test";
        JsonNode adminInvite = created(postJson("/api/v1/invitations", ownerToken,
                body("organizationId", env.organization(), "email", adminEmail,
                        "roleCode", "HOSPITAL_ADMIN", "branchId", branch)));
        return accept(adminInvite, adminEmail);
    }

    private UUID accept(JsonNode invitation, String email) throws Exception {
        JsonNode accepted = okData(mvc.perform(acceptRequest(tokenFrom(invitation.path("inviteUrl").asText()), email)));
        return UUID.fromString(accepted.path("userId").asText());
    }

    private MockHttpServletRequestBuilder acceptRequest(String token, String email) throws Exception {
        return post("/api/v1/invitations/accept").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body("token", token, "email", email,
                        "firstName", "Invited", "lastName", "Recipient", "password", PASSWORD)));
    }

    private String login(String email) throws Exception {
        return okData(postJson("/api/v1/auth/login", null, body("email", email, "password", PASSWORD)))
                .path("accessToken").asText();
    }

    private ResultActions postJson(String url, String token, Map<String, Object> payload) throws Exception {
        var request = post(url).contentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, bearer(token));
        }
        if (payload != null) {
            request.content(mapper.writeValueAsString(payload));
        }
        return mvc.perform(request);
    }

    private ResultActions getJson(String url, String token, String... params) throws Exception {
        var request = get(url).accept(MediaType.APPLICATION_JSON);
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, bearer(token));
        }
        for (int index = 0; index + 1 < params.length; index += 2) {
            request.param(params[index], params[index + 1]);
        }
        return mvc.perform(request);
    }

    private JsonNode okData(ResultActions actions) throws Exception {
        MvcResult response = actions.andReturn();
        if (response.getResponse().getStatus() >= 500 && response.getResolvedException() != null) {
            throw new AssertionError("Unexpected server exception during onboarding", response.getResolvedException());
        }
        MvcResult result = actions.andExpect(status().isOk()).andReturn();
        return data(result);
    }

    private JsonNode created(ResultActions actions) throws Exception {
        MvcResult result = actions.andExpect(status().isCreated()).andReturn();
        return data(result);
    }

    private JsonNode data(MvcResult result) throws Exception {
        return mapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    private static Map<String, Object> body(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int index = 0; index < keyValues.length; index += 2) {
            if (keyValues[index + 1] != null) {
                map.put((String) keyValues[index], keyValues[index + 1]);
            }
        }
        return map;
    }

    private static String bearer(String token) { return "Bearer " + token; }

    private static String code(UUID value) { return value.toString().substring(0, 8).toUpperCase(); }

    private static String tokenFrom(String inviteUrl) {
        Matcher matcher = TOKEN.matcher(inviteUrl == null ? "" : inviteUrl);
        if (!matcher.find()) {
            throw new IllegalStateException("Invitation URL did not contain a token: " + inviteUrl);
        }
        return matcher.group(1);
    }

    private static List<String> strings(JsonNode array) {
        List<String> values = new ArrayList<>();
        array.forEach(node -> values.add(node.asText()));
        return values;
    }
}
