package com.hms.onboarding;

import com.hms.testing.PostgresTestDatabase;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hms.metering.service.VisitMeteringService;
import com.hms.saasbilling.dto.request.SaasPaymentWebhookRequest;
import com.hms.saasbilling.service.SaasPaymentService;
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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * FLOW-03 Hospital Owner end-to-end exercise through the real REST controllers against a
 * disposable PostgreSQL database.
 *
 * <p>Verifies: branch onboarding (immutable admin email, payment-gated invitation), the
 * trusted-webhook payment activation path, visit metering (idempotent, amendment-aware), the
 * owner dashboard/report/alert scoping, and cross-tenant isolation.</p>
 */
@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=validate", "logging.level.root=WARN"})
@AutoConfigureMockMvc
@EnabledIf("databaseAvailable")
class Flow03HospitalOwnerBackendIntegrationTests {

    static boolean databaseAvailable() { return PostgresTestDatabase.available(); }
    @DynamicPropertySource static void database(DynamicPropertyRegistry properties) { PostgresTestDatabase.configure(properties); }

    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired PasswordEncoder encoder;
    @Autowired SaasPaymentService paymentService;
    @Autowired VisitMeteringService meteringService;

    private static final String PASSWORD = "Regression-only-password-42";

    // ------------------------------------------ Page 04/06/07: onboarding + payment + invitation

    @Test
    void onboardingInvitationIsLockedUntilVerifiedPaymentAndRecipientIsImmutable() throws Exception {
        Env env = onboardHospital(1);
        String ownerToken = provisionOwner(env);
        String adminEmail = "admin-" + UUID.randomUUID() + "@example.test";

        // Create the onboarding: branch + pending subscription + immutable admin email.
        JsonNode onboarding = created(postJson("/api/v1/owner/onboarding", ownerToken,
                body("organizationId", env.organization(), "branchName", "East Wing",
                        "branchCode", code(UUID.randomUUID()), "timezone", "UTC",
                        "planId", env.planId(), "adminEmail", adminEmail.toUpperCase())));
        UUID onboardingId = UUID.fromString(onboarding.path("id").asText());
        assertThat(onboarding.path("status").asText()).isEqualTo("PENDING_PAYMENT");
        assertThat(onboarding.path("invitationLocked").asBoolean()).isTrue();
        assertThat(onboarding.path("paymentRequired").asBoolean()).isTrue();
        // The persisted email is normalized server-side.
        assertThat(onboarding.path("adminEmail").asText()).isEqualTo(adminEmail);
        assertThat(onboarding.path("branchId").isNull()).isFalse();

        // The created branch is INACTIVE and the subscription is PENDING until payment.
        assertThat(jdbc.queryForObject("SELECT status FROM branches WHERE id = ?", String.class,
                UUID.fromString(onboarding.path("branchId").asText()))).isEqualTo("INACTIVE");
        assertThat(jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class,
                UUID.fromString(onboarding.path("subscriptionId").asText()))).isEqualTo("PENDING");

        // The invitation cannot be sent before verified payment.
        postJson("/api/v1/owner/onboarding/" + onboardingId + "/invitation", ownerToken, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("error.code").value("INVITATION_LOCKED"));
        JsonNode locked = okData(getJson("/api/v1/owner/onboarding/" + onboardingId + "/invitation", ownerToken));
        assertThat(locked.path("locked").asBoolean()).isTrue();
        assertThat(locked.path("adminEmail").asText()).isEqualTo(adminEmail);

        // Initiate payment: an issued invoice, a pending payment, and a pending transaction.
        JsonNode payment = created(postJson("/api/v1/owner/onboarding/" + onboardingId + "/payment",
                ownerToken, null));
        UUID paymentId = UUID.fromString(payment.path("paymentId").asText());
        String reference = payment.path("paymentReference").asText();
        assertThat(jdbc.queryForObject("SELECT status FROM saas_invoices WHERE id = ?", String.class,
                UUID.fromString(payment.path("invoiceId").asText()))).isEqualTo("ISSUED");

        // VERIFIED PAYMENT through the trusted webhook infrastructure (never a frontend flag).
        paymentService.completeFromGateway(new SaasPaymentWebhookRequest(
                paymentId, reference, "SUCCESS", "00", "GWREQ-" + UUID.randomUUID()));

        // Post-verification: onboarding ACTIVATED, branch ACTIVE, subscription ACTIVE.
        assertThat(jdbc.queryForObject("SELECT status FROM branch_onboarding WHERE id = ?", String.class,
                onboardingId)).isEqualTo("ACTIVATED");
        assertThat(jdbc.queryForObject("SELECT status FROM branches WHERE id = ?", String.class,
                UUID.fromString(onboarding.path("branchId").asText()))).isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class,
                UUID.fromString(onboarding.path("subscriptionId").asText()))).isEqualTo("ACTIVE");

        // Now the invitation can be sent; the recipient is derived from the saved record.
        JsonNode invitation = okData(postJson("/api/v1/owner/onboarding/" + onboardingId + "/invitation",
                ownerToken, null));
        assertThat(invitation.path("locked").asBoolean()).isFalse();
        assertThat(invitation.path("invitationStatus").asText()).isEqualTo("PENDING");
        UUID invitationId = UUID.fromString(invitation.path("invitationId").asText());
        assertThat(jdbc.queryForObject("SELECT email FROM hospital_owner_invitations WHERE id = ?",
                String.class, invitationId)).isEqualTo(adminEmail);
        assertThat(jdbc.queryForObject("SELECT branch_id FROM hospital_owner_invitations WHERE id = ?",
                UUID.class, invitationId)).isEqualTo(UUID.fromString(onboarding.path("branchId").asText()));

        // Idempotent: a second send never duplicates or changes the recipient.
        JsonNode again = okData(postJson("/api/v1/owner/onboarding/" + onboardingId + "/invitation",
                ownerToken, null));
        assertThat(again.path("invitationId").asText()).isEqualTo(invitationId.toString());
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM hospital_owner_invitations WHERE organization_id = ? AND email = ?",
                Integer.class, env.organization(), adminEmail)).isEqualTo(1);
    }

    @Test
    void failedPaymentKeepsInvitationLocked() throws Exception {
        Env env = onboardHospital(1);
        String ownerToken = provisionOwner(env);
        JsonNode onboarding = created(postJson("/api/v1/owner/onboarding", ownerToken,
                body("organizationId", env.organization(), "branchName", "West Wing",
                        "branchCode", code(UUID.randomUUID()), "planId", env.planId(),
                        "adminEmail", "admin-" + UUID.randomUUID() + "@example.test")));
        UUID onboardingId = UUID.fromString(onboarding.path("id").asText());
        JsonNode payment = created(postJson("/api/v1/owner/onboarding/" + onboardingId + "/payment",
                ownerToken, null));

        paymentService.completeFromGateway(new SaasPaymentWebhookRequest(
                UUID.fromString(payment.path("paymentId").asText()), payment.path("paymentReference").asText(),
                "FAILED", "05", "GWREQ-" + UUID.randomUUID()));

        assertThat(jdbc.queryForObject("SELECT status FROM branch_onboarding WHERE id = ?", String.class,
                onboardingId)).isEqualTo("PAYMENT_FAILED");
        postJson("/api/v1/owner/onboarding/" + onboardingId + "/invitation", ownerToken, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("error.code").value("INVITATION_LOCKED"));

        // A retry may be initiated again from the failed state.
        created(postJson("/api/v1/owner/onboarding/" + onboardingId + "/payment", ownerToken, null));
    }

    @Test
    void duplicateBranchCodeAndAdminEmailAreRejected() throws Exception {
        Env env = onboardHospital(1);
        String ownerToken = provisionOwner(env);
        String branchCode = code(UUID.randomUUID());
        String adminEmail = "admin-" + UUID.randomUUID() + "@example.test";
        created(postJson("/api/v1/owner/onboarding", ownerToken,
                body("organizationId", env.organization(), "branchName", "Block A",
                        "branchCode", branchCode, "planId", env.planId(), "adminEmail", adminEmail)));
        postJson("/api/v1/owner/onboarding", ownerToken,
                body("organizationId", env.organization(), "branchName", "Block B",
                        "branchCode", branchCode, "planId", env.planId(),
                        "adminEmail", "other-" + UUID.randomUUID() + "@example.test"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("error.code").value("BRANCH_CODE_ALREADY_EXISTS"));
        postJson("/api/v1/owner/onboarding", ownerToken,
                body("organizationId", env.organization(), "branchName", "Block C",
                        "branchCode", code(UUID.randomUUID()), "planId", env.planId(), "adminEmail", adminEmail))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("error.code").value("ONBOARDING_EMAIL_EXISTS"));
    }

    // ------------------------------------------ Visit metering rules

    @Test
    void visitMeteringCountsIndependentAndFollowUpConsultationsButExcludesAmendmentsAndDuplicates()
            throws Exception {
        Env env = onboardHospital(1);
        UUID branchId = env.branchA();
        UUID doctorId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        // An active, current branch-level subscription.
        UUID subscriptionId = UUID.randomUUID();
        jdbc.update("INSERT INTO subscriptions (id,organization_id,branch_id,plan_id,status,start_at,"
                        + "current_period_start,current_period_end,price_snapshot,currency_code,created_at,updated_at)"
                        + " VALUES (?,?,?,?, 'ACTIVE', now(), now(), now() + interval '30 days', 100.0000, 'INR', now(), now())",
                subscriptionId, env.organization(), branchId, env.planId());

        UUID independent = completedConsultation(env, branchId, doctorId, patientId, null);
        // +1 for the first independent completed consultation.
        assertThat(meteringService.meterConsultation(independent)).isTrue();
        // Duplicate processing is an idempotent no-op.
        assertThat(meteringService.meterConsultation(independent)).isFalse();

        // An amendment correction links to the original and must not be double-counted.
        UUID amendment = completedConsultation(env, branchId, doctorId, patientId, independent);
        assertThat(meteringService.meterConsultation(amendment)).isFalse();

        // A follow-up (independent) consultation on the same patient counts.
        UUID followUp = completedConsultation(env, branchId, doctorId, patientId, null);
        assertThat(meteringService.meterConsultation(followUp)).isTrue();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM visit_usage_records WHERE branch_id = ?",
                Integer.class, branchId)).isEqualTo(2);
        assertThat(jdbc.queryForObject(
                "SELECT coalesce(sum(visit_count),0) FROM visit_usage_records WHERE branch_id = ?",
                Integer.class, branchId)).isEqualTo(2);
    }

    // ------------------------------------------ Pages 01/02/05/08/09 + isolation

    @Test
    void ownerDashboardOrganizationSubscriptionsReportsAndAlertsAreScopedToCaller() throws Exception {
        Env env = onboardHospital(2);
        String ownerToken = provisionOwner(env);

        JsonNode dashboard = okData(getJson("/api/v1/owner/dashboard", ownerToken));
        assertThat(dashboard.path("organizationId").asText()).isEqualTo(env.organization().toString());
        assertThat(dashboard.path("totalBranches").asLong()).isEqualTo(2);
        assertThat(dashboard.path("branchSummaries").isArray()).isTrue();
        assertThat(dashboard.path("usageTrends").size()).isEqualTo(4);

        JsonNode organization = okData(getJson("/api/v1/owner/organization", ownerToken));
        assertThat(organization.path("organizationId").asText()).isEqualTo(env.organization().toString());
        assertThat(organization.path("branchCount").asLong()).isEqualTo(2);

        JsonNode subscriptions = okData(getJson("/api/v1/owner/subscriptions", ownerToken));
        assertThat(subscriptions.isArray()).isTrue();

        JsonNode report = okData(getJson("/api/v1/owner/reports", ownerToken));
        assertThat(report.path("organizationId").asText()).isEqualTo(env.organization().toString());
        assertThat(report.path("historicalTrends").size()).isEqualTo(30);

        JsonNode alerts = okData(getJson("/api/v1/owner/alerts", ownerToken));
        assertThat(alerts.path("alerts").isArray()).isTrue();

        // An administrator cannot access the owner dashboard.
        String adminEmail = "admin-" + UUID.randomUUID() + "@example.test";
        JsonNode adminInvite = created(postJson("/api/v1/invitations", ownerToken,
                body("organizationId", env.organization(), "email", adminEmail,
                        "roleCode", "HOSPITAL_ADMIN", "branchId", env.branchA())));
        accept(adminInvite, adminEmail);
        String adminToken = login(adminEmail);
        mvc.perform(get("/api/v1/owner/dashboard").header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("error.code").value("ACCESS_DENIED"));
    }

    @Test
    void ownerCannotAccessAnotherHospitalsOnboarding() throws Exception {
        Env first = onboardHospital(1);
        String firstOwner = provisionOwner(first);
        JsonNode onboarding = created(postJson("/api/v1/owner/onboarding", firstOwner,
                body("organizationId", first.organization(), "branchName", "Secret Wing",
                        "branchCode", code(UUID.randomUUID()), "planId", first.planId(),
                        "adminEmail", "admin-" + UUID.randomUUID() + "@example.test")));
        UUID onboardingId = UUID.fromString(onboarding.path("id").asText());

        Env second = onboardHospital(1);
        String secondOwner = provisionOwner(second);
        mvc.perform(get("/api/v1/owner/onboarding/" + onboardingId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(secondOwner)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("error.code").value("ORGANIZATION_ACCESS_DENIED"));
        // The second hospital's onboarding list never leaks the first hospital's records.
        JsonNode listing = okData(getJson("/api/v1/owner/onboarding", secondOwner));
        assertThat(listing.size()).isZero();
    }

    // ------------------------------------------------------------------------------------ helpers

    private record Env(UUID company, UUID planId, UUID organization, UUID branchA, UUID branchB,
                       String platformToken, String ownerEmail) { }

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
        return new Env(company, planId, organization, branchA, branchB, platformToken, ownerEmail);
    }

    /** Issues the owner invitation through the platform and accepts it, returning an owner token. */
    private String provisionOwner(Env env) throws Exception {
        JsonNode ownerInvite = created(postJson("/api/v1/invitations", env.platformToken(),
                body("organizationId", env.organization(), "email", env.ownerEmail())));
        accept(ownerInvite, env.ownerEmail());
        return login(env.ownerEmail());
    }

    private UUID createBranch(String token, UUID organization, String name) throws Exception {
        return UUID.fromString(created(postJson("/api/v1/branches", token,
                body("organizationId", organization, "name", name, "code", code(UUID.randomUUID()),
                        "timezone", "UTC", "status", "ACTIVE"))).path("id").asText());
    }

    /** Inserts a COMPLETED consultation for a fresh OPD visit, optionally linked to an original. */
    private UUID completedConsultation(Env env, UUID branchId, UUID doctorId, UUID patientId, UUID previous)
            throws Exception {
        UUID visitId = UUID.randomUUID();
        jdbc.update("INSERT INTO opd_visits (id,organization_id,branch_id,patient_id,doctor_id,status,"
                        + " check_in_at,created_at,updated_at)"
                        + " VALUES (?,?,?,?,?, 'COMPLETED', now(), now(), now())",
                visitId, env.organization(), branchId, patientId, doctorId);
        UUID consultationId = UUID.randomUUID();
        if (previous == null) {
            jdbc.update("INSERT INTO consultations (id,opd_visit_id,doctor_id,status,completed_at,created_at,updated_at)"
                            + " VALUES (?,?,?, 'COMPLETED', now(), now(), now())",
                    consultationId, visitId, doctorId);
        } else {
            jdbc.update("INSERT INTO consultations (id,opd_visit_id,doctor_id,status,completed_at,"
                            + " previous_consultation_id,created_at,updated_at)"
                            + " VALUES (?,?,?, 'COMPLETED', now(), ?, now(), now())",
                    consultationId, visitId, doctorId, previous);
        }
        return consultationId;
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
        var matcher = java.util.regex.Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(inviteUrl == null ? "" : inviteUrl);
        if (!matcher.find()) {
            throw new IllegalStateException("Invitation URL did not contain a token: " + inviteUrl);
        }
        return matcher.group(1);
    }
}
