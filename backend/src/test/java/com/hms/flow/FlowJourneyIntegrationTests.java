package com.hms.flow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hms.modules.auth.service.AccessContextService;
import com.hms.modules.hospitalurl.service.HospitalUrlService;
import com.hms.roles.superadmin.bootstrap.PlatformBootstrapRunner;
import com.hms.modules.invitation.dto.request.InvitationAcceptRequest;
import com.hms.modules.invitation.service.HospitalOwnerInvitationService;
import com.hms.security.AuthenticatedUser;
import com.hms.security.HmsAuthenticationToken;
import com.hms.testing.PostgresTestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.core.env.Environment;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Live end-to-end verification of the combined FLOW-01 (super-admin hospital onboarding) and
 * FLOW-02 (hospital-owner / administrator / staff onboarding) journey.
 *
 * <p>Exercises the real HTTP surface (Spring Security filter chain + controllers) against a real
 * PostgreSQL database populated by the real Flyway migrations. Business rules are asserted through
 * both the API responses and direct SQL inspection of the persisted state.</p>
 */
@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "logging.level.root=WARN",
        "hms.tenant.base-domain=localhost",
        "hms.security.cors.allowed-origins=http://localhost",
        "hms.bootstrap.super-admin.enabled=true",
        "hms.bootstrap.organization.name=Tenant Hospital",
        "hms.bootstrap.organization.code=HMSBOOT",
        "hms.bootstrap.organization.email=contact@hms.local",
        "hms.bootstrap.super-admin.enabled=true",
        "hms.bootstrap.super-admin.email=admin@hms.local",
        "hms.bootstrap.super-admin.password=Platform-bootstrap-pass-42",
        "hms.bootstrap.super-admin.first-name=Platform",
        "hms.bootstrap.super-admin.last-name=Administrator"
})
@AutoConfigureMockMvc
@EnabledIf("databaseAvailable")
class FlowJourneyIntegrationTests {
    private static final String PLATFORM_HOST = "localhost";

    static boolean databaseAvailable() { return PostgresTestDatabase.available(); }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) { PostgresTestDatabase.configure(properties); }

    private static final String SUPER_ADMIN_EMAIL = "admin@hms.local";
    private static final String SUPER_ADMIN_PASSWORD = "Platform-bootstrap-pass-42";
    private static final String OWNER_PASSWORD = "Owner-onboard-pass-42";
    private static final String ADMIN_PASSWORD = "Admin-onboard-pass-42";
    private static final String STAFF_PASSWORD = "Staff-onboard-pass-42";

    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired PlatformBootstrapRunner bootstrap;
    @Autowired HospitalOwnerInvitationService invitationService;
    @Autowired AccessContextService accessContext;
    @Autowired HospitalUrlService hospitalUrlService;
    @Autowired Environment environment;

    private final Map<UUID, String> tenantHosts = new HashMap<>();
    private final Map<String, String> tokenHosts = new ConcurrentHashMap<>();
    private final Map<String, String> invitationHosts = new HashMap<>();
    private UUID platformUserId;

    @BeforeEach
    void ensurePlatformBootstrap() {
        assertThat(environment.getProperty("hms.tenant.base-domain")).isEqualTo(PLATFORM_HOST);
        // The runner is idempotent; invoking it here guarantees the super-admin fixture exists
        // even when the surrounding test harness does not execute ApplicationRunners.
        bootstrap.run(null);
    }

    // ---------------------------------------------------------------------------------------------
    // FLOW-01 -> FLOW-02 combined journey
    // ---------------------------------------------------------------------------------------------

    @Test
    void superAdminOnboardsOwnerAdminsAndStaffEndToEnd() throws Exception {
        JsonNode superLogin = login(SUPER_ADMIN_EMAIL, SUPER_ADMIN_PASSWORD);
        assertThat(values(superLogin.path("roles"))).contains("SUPER_ADMIN");
        String superToken = superLogin.path("accessToken").asText();

        // FLOW-01: platform super admin operates without an organization context and can list tenants.
        JsonNode organizations = getData(getJson("/api/v1/organizations", superToken, 200));
        assertThat(organizations.path("content").isArray()).isTrue();

        // FLOW-01: create the tenant organization and its two branches.
        UUID organizationId = createOrganization(superToken);
        UUID branchA = createBranch(superToken, organizationId, "Alpha");
        UUID branchB = createBranch(superToken, organizationId, "Beta");
        UUID planId = createPlan(superToken);

        // FLOW-1: authorized branch onboarding records unlock owner invitations.
        UUID onboardingA = UUID.randomUUID();
        jdbc.update("INSERT INTO branch_onboarding (id, organization_id, branch_id, plan_id, status, branch_name_snapshot, currency_code, visit_status, visit_required, plan_recommendation_status, client_interest_status, onboarding_status, request_source, created_at, updated_at) VALUES (?, ?, ?, ?, 'APPROVED', ?, 'INR', 'COMPLETED', false, 'NONE', 'INTERESTED', 'IN_PROGRESS', 'SUPER_ADMIN_ONBOARDING', now(), now())",
                onboardingA, organizationId, branchA, planId, "Alpha");
        UUID onboardingB = UUID.randomUUID();
        jdbc.update("INSERT INTO branch_onboarding (id, organization_id, branch_id, plan_id, status, branch_name_snapshot, currency_code, visit_status, visit_required, plan_recommendation_status, client_interest_status, onboarding_status, request_source, created_at, updated_at) VALUES (?, ?, ?, ?, 'APPROVED', ?, 'INR', 'COMPLETED', false, 'NONE', 'INTERESTED', 'IN_PROGRESS', 'SUPER_ADMIN_ONBOARDING', now(), now())",
                onboardingB, organizationId, branchB, planId, "Beta");

        // FLOW-01 (multi-branch rule): a branch-level subscription per branch, no org-wide row.
        subscribe(superToken, organizationId, branchA, planId);
        subscribe(superToken, organizationId, branchB, planId);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM subscriptions WHERE organization_id = ? AND branch_id IS NOT NULL",
                Integer.class, organizationId)).isEqualTo(2);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM subscriptions WHERE organization_id = ? AND branch_id IS NULL",
                Integer.class, organizationId)).isZero();

        // FLOW-01: issue, validate and accept the hospital-owner invitation.
        String ownerEmail = "owner-" + shortId() + "@example.test";
        String ownerToken = issueInvitation(superToken, organizationId, ownerEmail, "HOSPITAL_OWNER", null);

        JsonNode preview = getData(getJson("/api/v1/invitations/validate?token=" + ownerToken, null, 200,
                invitationHost(ownerToken)));
        assertThat(preview.path("valid").asBoolean()).isTrue();
        assertThat(preview.path("roleCode").asText()).isEqualTo("HOSPITAL_OWNER");
        assertThat(preview.path("email").asText()).isEqualTo(ownerEmail);
        assertThat(preview.path("branchId").isMissingNode() || preview.path("branchId").isNull()).isTrue();

        JsonNode acceptedOwner = acceptInvitation(ownerToken, ownerEmail, "Owner", "One", OWNER_PASSWORD);
        assertThat(acceptedOwner.path("roleCode").asText()).isEqualTo("HOSPITAL_OWNER");
        UUID ownerId = UUID.fromString(acceptedOwner.path("userId").asText());
        // The owner is scoped to every active branch of the hospital.
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM user_branches WHERE user_id = ? AND status = 'ACTIVE'",
                Integer.class, ownerId)).isEqualTo(2);

        // FLOW-02: the owner signs in and onboards branch-pinned administrators.
        JsonNode ownerLogin = login(ownerEmail, OWNER_PASSWORD);
        assertThat(values(ownerLogin.path("roles"))).contains("HOSPITAL_OWNER");
        String ownerAccess = ownerLogin.path("accessToken").asText();

        String adminAEmail = "admin-a-" + shortId() + "@example.test";
        String adminBEmail = "admin-b-" + shortId() + "@example.test";

        // An administrator invitation without a branch is rejected.
        postJson("/api/v1/invitations", ownerAccess, invitationBody(organizationId, adminAEmail, "HOSPITAL_ADMIN", null), 400);

        String adminAToken = issueInvitation(ownerAccess, organizationId, adminAEmail, "HOSPITAL_ADMIN", branchA);
        String adminBToken = issueInvitation(ownerAccess, organizationId, adminBEmail, "HOSPITAL_ADMIN", branchB);
        acceptInvitation(adminAToken, adminAEmail, "Admin", "A", ADMIN_PASSWORD);
        acceptInvitation(adminBToken, adminBEmail, "Admin", "B", ADMIN_PASSWORD);

        String adminAAccess = login(adminAEmail, ADMIN_PASSWORD).path("accessToken").asText();
        String adminBAccess = login(adminBEmail, ADMIN_PASSWORD).path("accessToken").asText();

        // FLOW-02: the administrator's active branch is the one the invitation was pinned to.
        assertThat(getData(getJson("/api/v1/me", adminAAccess, 200)).path("branchId").asText()).isEqualTo(branchA.toString());
        assertThat(getData(getJson("/api/v1/me", adminBAccess, 200)).path("branchId").asText()).isEqualTo(branchB.toString());

        // FLOW-02: administrator A creates a doctor in its own branch.
        String doctorEmail = "doctor-" + shortId() + "@example.test";
        JsonNode doctor = getData(postJson("/api/v1/users", adminAAccess, staffBody(organizationId, doctorEmail, "DOCTOR", branchA), 201));
        assertThat(doctor.path("roles").get(0).path("code").asText()).isEqualTo("DOCTOR");
        assertThat(doctor.path("branches").get(0).path("id").asText()).isEqualTo(branchA.toString());

        // The new staff account can authenticate.
        String doctorAccess = login(doctorEmail, STAFF_PASSWORD).path("accessToken").asText();
        getJson("/api/v1/me", doctorAccess, 200);

        // FLOW-02 isolation: administrator A cannot create staff in branch B ...
        postJson("/api/v1/users", adminAAccess, staffBody(organizationId, "reject-" + shortId() + "@example.test", "DOCTOR", branchB), 403);

        // ... nor read an account that only exists in branch B.
        String receptionistEmail = "reception-" + shortId() + "@example.test";
        JsonNode receptionist = getData(postJson("/api/v1/users", adminBAccess, staffBody(organizationId, receptionistEmail, "RECEPTIONIST", branchB), 201));
        UUID receptionistId = UUID.fromString(receptionist.path("id").asText());
        getJson("/api/v1/users/" + receptionistId, adminAAccess, 403);

        // ... nor elevate a staff account to a privileged platform role.
        postJson("/api/v1/users", adminAAccess, staffBody(organizationId, "escalate-" + shortId() + "@example.test", "SUPER_ADMIN", branchA), 403);

        // Exactly one account per email was created across the whole journey.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE email = ?", Integer.class, doctorEmail)).isEqualTo(1);
    }

    // ---------------------------------------------------------------------------------------------
    // FLOW-02 single-branch rule: organization-wide subscription grants branch entitlements
    // ---------------------------------------------------------------------------------------------

    @Test
    void singleBranchHospitalResolvesOrganizationWideSubscriptionEntitlements() throws Exception {
        String superToken = login(SUPER_ADMIN_EMAIL, SUPER_ADMIN_PASSWORD).path("accessToken").asText();
        UUID organizationId = createOrganization(superToken);
        UUID branchId = createBranch(superToken, organizationId, "Solo");
        UUID planId = createPlan(superToken);
        linkFeature(planId, "LAB_ENABLED");

        // A single-branch hospital is entitled through one organization-wide subscription.
        subscribe(superToken, organizationId, null, planId);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM subscriptions WHERE organization_id = ? AND branch_id IS NULL",
                Integer.class, organizationId)).isEqualTo(1);

        Set<String> features = accessContext.featuresForBranch(branchId);
        assertThat(features).contains("LAB_ENABLED");
    }

    // ---------------------------------------------------------------------------------------------
    // FLOW-02 concurrency: an invitation token is single-use
    // ---------------------------------------------------------------------------------------------

    @Test
    void concurrentInvitationAcceptanceCreatesExactlyOneAccount() throws Exception {
        String superToken = login(SUPER_ADMIN_EMAIL, SUPER_ADMIN_PASSWORD).path("accessToken").asText();
        UUID organizationId = createOrganization(superToken);
        UUID branchId = createBranch(superToken, organizationId, "Race");
        UUID planId = createPlan(superToken);
        String ownerEmail = "race-owner-" + shortId() + "@example.test";

        // FLOW-1: authorized branch onboarding record unlocks owner invitation.
        UUID onboardingId = UUID.randomUUID();
        jdbc.update("INSERT INTO branch_onboarding (id, organization_id, branch_id, plan_id, status, branch_name_snapshot, currency_code, visit_status, visit_required, plan_recommendation_status, client_interest_status, onboarding_status, request_source, created_at, updated_at) VALUES (?, ?, ?, ?, 'APPROVED', ?, 'INR', 'COMPLETED', false, 'NONE', 'INTERESTED', 'IN_PROGRESS', 'SUPER_ADMIN_ONBOARDING', now(), now())",
                onboardingId, organizationId, branchId, planId, "Race");

        String ownerToken = issueInvitation(superToken, organizationId, ownerEmail, "HOSPITAL_OWNER", null);
        acceptInvitation(ownerToken, ownerEmail, "Race", "Owner", OWNER_PASSWORD);
        String email = "race-" + shortId() + "@example.test";
        String rawToken = issueInvitation(superToken, organizationId, email, "HOSPITAL_ADMIN", branchId);

        InvitationAcceptRequest request = new InvitationAcceptRequest(
                rawToken, email, "Race", null, "Winner", null, ADMIN_PASSWORD);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> acceptOnce = () -> {
            start.await(10, TimeUnit.SECONDS);
            try {
                invitationService.accept(request, tenantHost(organizationId));
                return true;
            } catch (Exception expected) {
                return false;
            }
        };
        List<Boolean> results;
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(acceptOnce);
            var second = pool.submit(acceptOnce);
            start.countDown();
            results = List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS));
        }
        assertThat(results).containsExactlyInAnyOrder(true, false);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE email = ?", Integer.class, email)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM hospital_owner_invitations WHERE email = ? AND status = 'ACCEPTED'",
                Integer.class, email)).isEqualTo(1);
    }

    // ---------------------------------------------------------------------------------------------
    // FLOW-01/FLOW-02 cross-organization isolation
    // ---------------------------------------------------------------------------------------------

    @Test
    void crossOrganizationInvitationAccessIsDenied() throws Exception {
        String superToken = login(SUPER_ADMIN_EMAIL, SUPER_ADMIN_PASSWORD).path("accessToken").asText();

        UUID organizationOne = createOrganization(superToken);

        UUID organizationTwo = createOrganization(superToken);
        UUID planIdTwo = createPlan(superToken);
        UUID branchTwo = createBranch(superToken, organizationTwo, "Beta");

        // FLOW-1: authorized branch onboarding record unlocks owner invitation.
        UUID onboardingId = UUID.randomUUID();
        jdbc.update("INSERT INTO branch_onboarding (id, organization_id, branch_id, plan_id, status, branch_name_snapshot, currency_code, visit_status, visit_required, plan_recommendation_status, client_interest_status, onboarding_status, request_source, created_at, updated_at) VALUES (?, ?, ?, ?, 'APPROVED', ?, 'INR', 'COMPLETED', false, 'NONE', 'INTERESTED', 'IN_PROGRESS', 'SUPER_ADMIN_ONBOARDING', now(), now())",
                onboardingId, organizationTwo, branchTwo, planIdTwo, "Beta");

        String ownerTwoEmail = "owner2-" + shortId() + "@example.test";
        String ownerTwoToken = issueInvitation(superToken, organizationTwo, ownerTwoEmail, "HOSPITAL_OWNER", null);
        acceptInvitation(ownerTwoToken, ownerTwoEmail, "Owner", "Two", OWNER_PASSWORD);
        String ownerTwoAccess = login(ownerTwoEmail, OWNER_PASSWORD).path("accessToken").asText();

        getJson("/api/v1/me", ownerTwoAccess, 403, tenantHost(organizationOne));
        getJson("/api/v1/invitations/validate?token=" + ownerTwoToken, null, 401,
                tenantHost(organizationOne));

        // The owner of organization two cannot enumerate or issue invitations for organization one.
        getJson("/api/v1/invitations?organizationId=" + organizationOne, ownerTwoAccess, 403);
        postJson("/api/v1/invitations", ownerTwoAccess,
                invitationBody(organizationOne, "intruder-" + shortId() + "@example.test", "HOSPITAL_OWNER", null), 403);

        // The owner of organization two cannot use a branch belonging to organization one.
        UUID branchOne = createBranch(superToken, organizationOne, "Alpha");
        postJson("/api/v1/invitations", ownerTwoAccess,
                invitationBody(organizationTwo, "mismatch-" + shortId() + "@example.test", "HOSPITAL_ADMIN", branchOne), 404);
        assertThat(branchTwo).isNotNull();
    }

    // ---------------------------------------------------------------------------------------------
    // Security boundary: authentication vs authorization failures
    // ---------------------------------------------------------------------------------------------

    @Test
    void unauthenticatedAndUnauthorizedRequestsAreRejected() throws Exception {
        mvc.perform(get("/api/v1/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/organizations/current")).andExpect(status().isUnauthorized());

        String superToken = login(SUPER_ADMIN_EMAIL, SUPER_ADMIN_PASSWORD).path("accessToken").asText();
        UUID organizationId = createOrganization(superToken);
        UUID branchId = createBranch(superToken, organizationId, "Field");
        UUID planId = createPlan(superToken);
        String ownerEmail = "owner-" + shortId() + "@example.test";

        // FLOW-1: authorized branch onboarding record unlocks owner invitation.
        UUID onboardingId = UUID.randomUUID();
        jdbc.update("INSERT INTO branch_onboarding (id, organization_id, branch_id, plan_id, status, branch_name_snapshot, currency_code, visit_status, visit_required, plan_recommendation_status, client_interest_status, onboarding_status, request_source, created_at, updated_at) VALUES (?, ?, ?, ?, 'APPROVED', ?, 'INR', 'COMPLETED', false, 'NONE', 'INTERESTED', 'IN_PROGRESS', 'SUPER_ADMIN_ONBOARDING', now(), now())",
                onboardingId, organizationId, branchId, planId, "Field");

        String ownerToken = issueInvitation(superToken, organizationId, ownerEmail, "HOSPITAL_OWNER", null);
        acceptInvitation(ownerToken, ownerEmail, "Owner", "Field", OWNER_PASSWORD);
        String ownerAccess = login(ownerEmail, OWNER_PASSWORD).path("accessToken").asText();

        // A hospital owner is not a platform administrator and cannot create organizations.
        postJson("/api/v1/organizations", ownerAccess, Map.of(
                "name", "Forbidden", "code", "FORB-" + shortId(), "email", "forbidden@example.test",
                "timezone", "Asia/Kolkata", "currencyCode", "INR", "status", "ACTIVE"), 403);

        // The public invitation endpoints require no authentication.
        assertThat(branchId).isNotNull();
        getJson("/api/v1/invitations/validate?token=nonexistent-token-value", null, 404);
    }

    // ---------------------------------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------------------------------

    private JsonNode login(String email, String password) throws Exception {
        List<UUID> organizations = jdbc.query(
                "SELECT organization_id FROM users WHERE lower(email) = lower(?) ORDER BY created_at DESC LIMIT 1",
                (rs, row) -> rs.getObject("organization_id", UUID.class), email);
        UUID organizationId = organizations.isEmpty() ? null : organizations.get(0);
        String host = organizationId == null ? PLATFORM_HOST : tenantHost(organizationId);
        JsonNode response = getData(postJson("/api/v1/auth/login", null,
                Map.of("email", email, "password", password), 200, host));
        String accessToken = response.path("accessToken").asText();
        tokenHosts.put(accessToken, host);
        if (organizationId == null) {
            platformUserId = UUID.fromString(response.path("user").path("id").asText());
        }
        return response;
    }

    private UUID createOrganization(String token) throws Exception {
        String code = "ORG-" + shortId();
        JsonNode organization = getData(postJson("/api/v1/organizations", token, Map.of(
                "name", "Tenant Hospital " + code,
                "code", code,
                "email", code.toLowerCase() + "@example.test",
                "timezone", "Asia/Kolkata",
                "currencyCode", "INR",
                "status", "ACTIVE"), 201));
        UUID organizationId = UUID.fromString(organization.path("id").asText());
        String slug = organization.path("slug").asText();
        assertThat(organization.path("status").asText()).isEqualTo("ACTIVE");
        withPlatformIdentity(() -> {
            hospitalUrlService.reserveUrl(organizationId, slug, "http://" + slug + ".localhost:5173");
        });
        assertThat(jdbc.queryForObject(
                "SELECT status FROM hospital_urls WHERE organization_id = ? AND url_slug = ?",
                String.class, organizationId, slug)).isEqualTo("RESERVED");
        tenantHosts.put(organizationId, slug + ".localhost");
        return organizationId;
    }

    private UUID createBranch(String token, UUID organizationId, String name) throws Exception {
        UUID branchId = UUID.fromString(getData(postJson("/api/v1/branches", token, Map.of(
                "organizationId", organizationId.toString(),
                "name", name,
                "code", "BR-" + name.toUpperCase(java.util.Locale.ROOT) + "-" + shortId(),
                "timezone", "Asia/Kolkata",
                "status", "ACTIVE"), 201)).path("id").asText());
        if (jdbc.queryForObject("SELECT count(*) FROM branches WHERE organization_id = ?",
                Integer.class, organizationId) == 1) {
            // These invitation journeys start from an already completed Main Branch fixture.
            jdbc.update("UPDATE branches SET is_main_branch = true, setup_status = 'SETUP_COMPLETED' WHERE id = ?",
                    branchId);
            withPlatformIdentity(() -> hospitalUrlService.activateUrl(organizationId));
        }
        return branchId;
    }

    private UUID createPlan(String token) throws Exception {
        return UUID.fromString(getData(postJson("/api/v1/plans", token, Map.of(
                "name", "Standard",
                "code", "PLAN-" + shortId(),
                "billingCycle", "MONTHLY",
                "price", new BigDecimal("4999.00"),
                "currencyCode", "INR",
                "trialDays", 14,
                "status", "ACTIVE",
                "storageLimitGb", 1), 201)).path("id").asText());
    }

    private void subscribe(String token, UUID organizationId, UUID branchId, UUID planId) throws Exception {
        Instant now = Instant.now();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("organizationId", organizationId.toString());
        body.put("branchId", branchId == null ? null : branchId.toString());
        body.put("planId", planId.toString());
        body.put("status", "ACTIVE");
        body.put("startAt", now.minusSeconds(86400).toString());
        body.put("currentPeriodStart", now.minusSeconds(86400).toString());
        body.put("currentPeriodEnd", now.plusSeconds(30 * 86400L).toString());
        postJson("/api/v1/subscriptions", token, body, 201);
    }

    private void linkFeature(UUID planId, String featureCode) {
        jdbc.update("INSERT INTO features (id,code,name,status,created_at,updated_at) "
                + "VALUES (?, ?, ?, 'ACTIVE', now(), now()) ON CONFLICT (code) DO NOTHING",
                UUID.randomUUID(), featureCode, featureCode);
        UUID featureId = jdbc.queryForObject("SELECT id FROM features WHERE code = ?", UUID.class, featureCode);
        jdbc.update("INSERT INTO plan_features (id,plan_id,feature_id,enabled,created_at,updated_at) "
                + "VALUES (?, ?, ?, true, now(), now())", UUID.randomUUID(), planId, featureId);
    }

    private String issueInvitation(String token, UUID organizationId, String email, String roleCode, UUID branchId)
            throws Exception {
        JsonNode data = getData(postJson("/api/v1/invitations", token,
                invitationBody(organizationId, email, roleCode, branchId), 201));
        String inviteUrl = data.path("inviteUrl").asText();
        assertThat(inviteUrl).contains("token=");
        String rawToken = inviteUrl.substring(inviteUrl.indexOf("token=") + "token=".length()).split("&", 2)[0];
        invitationHosts.put(rawToken, tenantHost(organizationId));
        return rawToken;
    }

    private Map<String, Object> invitationBody(UUID organizationId, String email, String roleCode, UUID branchId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("organizationId", organizationId.toString());
        body.put("email", email);
        body.put("roleCode", roleCode);
        body.put("branchId", branchId == null ? null : branchId.toString());
        return body;
    }

    private JsonNode acceptInvitation(String rawToken, String email, String first, String last, String password)
            throws Exception {
        return getData(postJson("/api/v1/invitations/accept", null, Map.of(
                "token", rawToken,
                "email", email,
                "firstName", first,
                "lastName", last,
                "password", password), 200, invitationHost(rawToken)));
    }

    private Map<String, Object> staffBody(UUID organizationId, String email, String roleCode, UUID branchId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("organizationId", organizationId.toString());
        body.put("firstName", "Staff");
        body.put("lastName", "Member");
        body.put("email", email);
        body.put("password", STAFF_PASSWORD);
        body.put("roleCode", roleCode);
        body.put("branchId", branchId == null ? null : branchId.toString());
        return body;
    }

    private JsonNode postJson(String url, String token, Object body, int expectedStatus) throws Exception {
        String host = token == null ? PLATFORM_HOST : tokenHosts.get(token);
        if (host == null) throw new IllegalStateException("No test hostname registered for authenticated token");
        return postJson(url, token, body, expectedStatus, host);
    }

    private JsonNode postJson(String url, String token, Object body, int expectedStatus, String host) throws Exception {
        MockHttpServletRequestBuilder request = post(url).contentType(MediaType.APPLICATION_JSON);
        request.header("Host", host);
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (body != null) request.content(mapper.writeValueAsString(body));
        var result = mvc.perform(request).andExpect(status().is(expectedStatus)).andReturn();
        return read(result.getResponse().getContentAsString());
    }

    private JsonNode getJson(String url, String token, int expectedStatus) throws Exception {
        String host = token == null ? PLATFORM_HOST : tokenHosts.get(token);
        if (host == null) throw new IllegalStateException("No test hostname registered for authenticated token");
        return getJson(url, token, expectedStatus, host);
    }

    private JsonNode getJson(String url, String token, int expectedStatus, String host) throws Exception {
        MockHttpServletRequestBuilder request = get(url);
        request.header("Host", host);
        if (token != null) request.header("Authorization", "Bearer " + token);
        var result = mvc.perform(request).andExpect(status().is(expectedStatus)).andReturn();
        return read(result.getResponse().getContentAsString());
    }

    private String tenantHost(UUID organizationId) {
        String host = tenantHosts.get(organizationId);
        if (host == null) throw new IllegalStateException("No active test hostname for organization " + organizationId);
        return host;
    }

    private String invitationHost(String rawToken) {
        String host = invitationHosts.get(rawToken);
        if (host == null) throw new IllegalStateException("No test hostname registered for invitation token");
        return host;
    }

    private void withPlatformIdentity(Runnable action) {
        if (platformUserId == null) throw new IllegalStateException("Platform login must run before URL fixture setup");
        SecurityContext previous = SecurityContextHolder.getContext();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new HmsAuthenticationToken(
                new AuthenticatedUser(platformUserId, null, null, Set.of("SUPER_ADMIN"), Set.of(), 0), List.of(), null));
        SecurityContextHolder.setContext(context);
        try {
            action.run();
        } finally {
            SecurityContextHolder.setContext(previous);
        }
    }

    private JsonNode read(String content) throws Exception {
        return content == null || content.isBlank() ? mapper.createObjectNode() : mapper.readTree(content);
    }

    private JsonNode getData(JsonNode root) {
        return root.path("data");
    }

    private static List<String> values(JsonNode array) {
        List<String> result = new java.util.ArrayList<>();
        if (array != null && array.isArray()) {
            array.forEach(node -> result.add(node.asText()));
        }
        return result;
    }

    private static String shortId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
