package com.hms.modules.onboarding;

import com.hms.testing.PostgresTestDatabase;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hms.modules.metering.service.VisitMeteringService;
import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.invitation.service.HospitalOwnerInvitationService;
import com.hms.modules.saasbilling.dto.request.SaasPaymentWebhookRequest;
import com.hms.modules.saasbilling.service.SaasPaymentService;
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
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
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
@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=none", "logging.level.root=WARN",
        "hms.rate-limit.enabled=false"})
@AutoConfigureMockMvc
@RecordApplicationEvents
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
    @Autowired ApplicationEvents applicationEvents;
    @Autowired HospitalOwnerInvitationService invitationService;

    private static final String PASSWORD = "Regression-only-password-42";

    private record SuperAdminVisit(Env env, UUID branchId, UUID onboardingId, UUID subscriptionId,
            String ownerToken, String ownerEmail) { }

    private SuperAdminVisit registerSuperAdminVisit() throws Exception {
        Env env = onboardHospital(1);
        String ownerEmail = "visit-owner-" + UUID.randomUUID() + "@example.test";
        jdbc.update("UPDATE organizations SET owner_email = ? WHERE id = ?", ownerEmail, env.organization());
        Map<String, Object> branch = body("name", "Visit Main", "phone", "9876543210",
                "email", "visit-branch-" + UUID.randomUUID() + "@example.test", "address", "Test campus",
                "city", "Pune", "state", "Maharashtra", "pin", "411001",
                "country", "India", "visitRequired", true, "mainBranch", true);
        JsonNode registration = created(mvc.perform(post("/api/v1/super-admin/branch-registrations")
                .header(HttpHeaders.AUTHORIZATION, bearer(env.platformToken()))
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body("organizationId", env.organization(),
                        "planId", env.planId().toString(), "branches", List.of(branch))))));
        UUID branchId = UUID.fromString(registration.path("branches").get(0).path("id").asText());
        UUID onboardingId = jdbc.queryForObject("SELECT id FROM branch_onboarding WHERE branch_id = ?", UUID.class, branchId);
        UUID subscriptionId = jdbc.queryForObject("SELECT subscription_id FROM branch_onboarding WHERE id = ?", UUID.class, onboardingId);
        assertThat(jdbc.queryForObject("SELECT setup_status FROM branches WHERE id = ?", String.class, branchId))
                .isEqualTo("SETUP_COMPLETED");
        assertThat(jdbc.queryForObject("SELECT status FROM branch_onboarding WHERE id = ?", String.class, onboardingId))
                .isEqualTo("PENDING_APPROVAL");
        assertThat(jdbc.queryForObject("SELECT request_source FROM branch_onboarding WHERE id = ?", String.class, onboardingId))
                .isEqualTo("SUPER_ADMIN_ONBOARDING");
        assertThat(jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class, subscriptionId))
                .isEqualTo("PENDING");
        NotificationEvent ownerInvitation = applicationEvents.stream(NotificationEvent.class)
                .filter(event -> ownerEmail.equalsIgnoreCase(event.recipient()))
                .filter(event -> "HOSPITAL_OWNER_INVITATION".equals(event.templateCode()))
                .findFirst().orElseThrow();
        String ownerUrl = resolveInviteUrl(String.valueOf(ownerInvitation.templateParams().get("inviteUrl")));
        okData(mvc.perform(acceptRequest(ownerUrl, ownerEmail)));
        return new SuperAdminVisit(env, branchId, onboardingId, subscriptionId, login(ownerEmail), ownerEmail);
    }

    private void submitSuperAdminVisitReport(SuperAdminVisit visit, UUID planId) throws Exception {
        okData(postJson("/api/v1/super-admin/onboarding/" + visit.onboardingId() + "/schedule-site-visit",
                visit.env().platformToken(), body("personName", "Site Inspector", "visitDate", java.time.LocalDate.now().plusDays(1).toString(),
                        "visitTime", "10:30")));
        okData(postJson("/api/v1/super-admin/onboarding/" + visit.onboardingId() + "/submit-site-visit",
                visit.env().platformToken(), body("report", "Site verified and ready for review",
                        "recommendedPlanId", planId)));
    }

    @Test
    void superAdminVisitApprovalStartsRecommendedSubscriptionOnlyAfterAdminLogin() throws Exception {
        SuperAdminVisit visit = registerSuperAdminVisit();
        String adminEmail = "visit-admin-" + UUID.randomUUID() + "@example.test";
        UUID recommendedPlanId = UUID.randomUUID();
        jdbc.update("INSERT INTO plans (id,name,code,billing_cycle,price,currency_code,trial_days,status,created_at,updated_at)"
                + " VALUES (?, 'Visit Recommended', ?, 'MONTHLY', 250.0000, 'INR', 0, 'ACTIVE', now(), now())",
                recommendedPlanId, "VISIT-" + code(UUID.randomUUID()));
        postJson("/api/v1/owner/onboarding/" + visit.onboardingId() + "/invitation", visit.ownerToken(),
                body("email", adminEmail)).andExpect(status().isBadRequest());
        submitSuperAdminVisitReport(visit, recommendedPlanId);
        UUID ownerId = jdbc.queryForObject("SELECT id FROM users WHERE email = ?", UUID.class, visit.ownerEmail());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE branch_id = ? AND user_id = ?"
                        + " AND event_type = 'SITE_VISIT_RECOMMENDATION_SUBMITTED'", Integer.class, visit.branchId(), ownerId))
                .isEqualTo(1);
        JsonNode accepted = okData(postJson("/api/v1/owner/onboarding/" + visit.onboardingId()
                + "/plan-recommendation/decision", visit.ownerToken(), body("decision", "ACCEPT")));
        assertThat(accepted.path("ownerPlanDecision").asText()).isEqualTo("ACCEPT");
        JsonNode approved = okData(postJson("/api/v1/super-admin/onboarding/" + visit.onboardingId()
                + "/approve", visit.env().platformToken(), null));
        assertThat(approved.path("status").asText()).isEqualTo("APPROVED");
        assertThat(approved.path("invitationEligible").asBoolean()).isTrue();
        assertThat(jdbc.queryForObject("SELECT plan_id FROM subscriptions WHERE id = ?", UUID.class, visit.subscriptionId()))
                .isEqualTo(recommendedPlanId);
        assertThat(jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class, visit.subscriptionId()))
                .isEqualTo("PENDING");
        okData(postJson("/api/v1/owner/onboarding/" + visit.onboardingId() + "/invitation",
                visit.ownerToken(), body("email", adminEmail, "adminName", "Dr Visit Admin")));
        NotificationEvent adminInvitation = adminInvitationEvent(adminEmail);
        okData(mvc.perform(acceptRequest(resolveInviteUrl(String.valueOf(adminInvitation.templateParams().get("inviteUrl"))), adminEmail)));
        login(adminEmail);
        assertThat(jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class, visit.subscriptionId()))
                .isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("SELECT status FROM branches WHERE id = ?", String.class, visit.branchId()))
                .isEqualTo("ACTIVE");
    }

    @Test
    void superAdminVisitCustomPlanBecomesBranchScopedSubscriptionAfterOwnerAcceptance() throws Exception {
        SuperAdminVisit visit = registerSuperAdminVisit();
        okData(postJson("/api/v1/super-admin/onboarding/" + visit.onboardingId() + "/schedule-site-visit",
                visit.env().platformToken(), body("personName", "Site Inspector",
                        "visitDate", java.time.LocalDate.now().plusDays(1).toString(), "visitTime", "10:30")));
        JsonNode custom = created(postJson("/api/v1/super-admin/onboarding/" + visit.onboardingId() + "/custom-plan",
                visit.env().platformToken(), body("name", "Custom Visit Plan", "description", "Hospital package",
                        "price", 275.50, "billingDuration", "Three months", "durationMonths", 3,
                        "includedFeatures", List.of("OPD"), "customFeaturesLimits", Map.of(),
                        "terms", "Three month term")));
        JsonNode report = okData(postJson("/api/v1/super-admin/onboarding/" + visit.onboardingId() + "/submit-site-visit",
                visit.env().platformToken(), body("report", "Site verified",
                        "customPlanId", custom.path("id").asText())));
        assertThat(report.path("recommendedPlanSnapshot").path("id").asText()).isEqualTo(custom.path("id").asText());
        okData(postJson("/api/v1/owner/onboarding/" + visit.onboardingId() + "/plan-recommendation/decision",
                visit.ownerToken(), body("decision", "ACCEPT")));
        JsonNode approved = okData(postJson("/api/v1/super-admin/onboarding/" + visit.onboardingId() + "/approve",
                visit.env().platformToken(), null));
        assertThat(approved.path("status").asText()).isEqualTo("APPROVED");
        UUID planId = jdbc.queryForObject("SELECT plan_id FROM subscriptions WHERE id = ?", UUID.class, visit.subscriptionId());
        assertThat(jdbc.queryForObject("SELECT branch_id FROM plans WHERE id = ?", UUID.class, planId))
                .isEqualTo(visit.branchId());
        assertThat(jdbc.queryForObject("SELECT duration_months FROM plans WHERE id = ?", Integer.class, planId))
                .isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class, visit.subscriptionId()))
                .isEqualTo("PENDING");
        String adminEmail = "custom-visit-admin-" + UUID.randomUUID() + "@example.test";
        okData(postJson("/api/v1/owner/onboarding/" + visit.onboardingId() + "/invitation",
                visit.ownerToken(), body("email", adminEmail, "adminName", "Custom Plan Admin")));
        NotificationEvent invitation = adminInvitationEvent(adminEmail);
        okData(mvc.perform(acceptRequest(resolveInviteUrl(String.valueOf(invitation.templateParams().get("inviteUrl"))), adminEmail)));
        login(adminEmail);
        assertThat(jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class, visit.subscriptionId()))
                .isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("SELECT status FROM branches WHERE id = ?", String.class, visit.branchId()))
                .isEqualTo("ACTIVE");
    }

    @Test
    void superAdminVisitOwnerAndFinalReviewerRejectionsRecordSourceReasonAndTime() throws Exception {
        SuperAdminVisit ownerRejected = registerSuperAdminVisit();
        submitSuperAdminVisitReport(ownerRejected, ownerRejected.env().planId());
        JsonNode rejection = okData(postJson("/api/v1/owner/onboarding/" + ownerRejected.onboardingId()
                + "/plan-recommendation/decision", ownerRejected.ownerToken(),
                body("decision", "REJECT", "reason", "Report does not match our needs")));
        assertThat(rejection.path("status").asText()).isEqualTo("REJECTED");
        assertThat(rejection.path("rejectionSource").asText()).isEqualTo("HOSPITAL_OWNER");
        assertThat(rejection.path("rejectedAt").isNull()).isFalse();
        assertThat(rejection.path("invitationEligible").asBoolean()).isFalse();

        SuperAdminVisit reviewerRejected = registerSuperAdminVisit();
        submitSuperAdminVisitReport(reviewerRejected, reviewerRejected.env().planId());
        okData(postJson("/api/v1/owner/onboarding/" + reviewerRejected.onboardingId()
                + "/plan-recommendation/decision", reviewerRejected.ownerToken(), body("decision", "ACCEPT")));
        JsonNode finalRejection = okData(postJson("/api/v1/super-admin/onboarding/" + reviewerRejected.onboardingId()
                + "/reject", reviewerRejected.env().platformToken(), body("reason", "Final review failed")));
        assertThat(finalRejection.path("status").asText()).isEqualTo("REJECTED");
        assertThat(finalRejection.path("rejectionSource").asText()).isEqualTo("SUPER_ADMIN");
        assertThat(finalRejection.path("rejectionReason").asText()).isEqualTo("Final review failed");
        assertThat(finalRejection.path("rejectedAt").isNull()).isFalse();
    }

    @Test
    void noVisitBranchRegistrationInvitesAdminAndActivatesOnFirstLogin() throws Exception {
        Env env = onboardHospital(1);
        jdbc.update("UPDATE organizations SET hospital_type = 'GENERAL' WHERE id = ?", env.organization());
        String hospitalCode = jdbc.queryForObject("SELECT code FROM organizations WHERE id = ?", String.class, env.organization());
        JsonNode pending = okData(mvc.perform(get("/api/v1/super-admin/hospital-registrations/pending-branch-setup")
                .header(HttpHeaders.AUTHORIZATION, bearer(env.platformToken()))
                .param("search", hospitalCode).param("page", "0").param("size", "5")));
        assertThat(pending.path("totalElements").asLong()).isEqualTo(1);
        assertThat(pending.path("content").get(0).path("hospitalType").asText()).isEqualTo("GENERAL");
        assertThat(pending.path("content").get(0).path("branchSetupStatus").asText()).isEqualTo("SETUP_PENDING");
        JsonNode nextPage = okData(mvc.perform(get("/api/v1/super-admin/hospital-registrations/pending-branch-setup")
                .header(HttpHeaders.AUTHORIZATION, bearer(env.platformToken()))
                .param("search", hospitalCode).param("page", "1").param("size", "5")));
        assertThat(nextPage.path("totalElements").asLong()).isEqualTo(1);
        assertThat(nextPage.path("content").size()).isZero();
        String ownerEmail = "no-visit-owner-" + UUID.randomUUID() + "@example.test";
        String adminEmail = "no-visit-admin-" + UUID.randomUUID() + "@example.test";
        jdbc.update("UPDATE organizations SET owner_email = ? WHERE id = ?", ownerEmail, env.organization());
        Map<String, Object> branch = body("name", "No Visit Main", "phone", "9876543210",
                "email", "branch-" + UUID.randomUUID() + "@example.test", "address", "Test campus",
                "city", "Pune", "state", "Maharashtra", "pin", "411001",
                "country", "India", "visitRequired", false, "mainBranch", true);
        JsonNode registration = created(mvc.perform(post("/api/v1/super-admin/branch-registrations")
                .header(HttpHeaders.AUTHORIZATION, bearer(env.platformToken()))
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body("organizationId", env.organization(),
                        "planId", env.planId().toString(), "branches", List.of(branch))))));
        UUID branchId = UUID.fromString(registration.path("branches").get(0).path("id").asText());
        assertThat(jdbc.queryForObject("SELECT hospital_setup_status FROM organizations WHERE id = ?", String.class, env.organization()))
                .isEqualTo("SETUP_COMPLETED");
        JsonNode completedPage = okData(mvc.perform(get("/api/v1/super-admin/hospital-registrations/pending-branch-setup")
                .header(HttpHeaders.AUTHORIZATION, bearer(env.platformToken())).param("search", hospitalCode)));
        assertThat(completedPage.path("totalElements").asLong()).isZero();
        mvc.perform(post("/api/v1/super-admin/branch-registrations")
                .header(HttpHeaders.AUTHORIZATION, bearer(env.platformToken()))
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body("organizationId", env.organization(),
                        "planId", env.planId().toString(), "branches", List.of(branch)))))
                .andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM branches WHERE organization_id = ?", Integer.class, env.organization()))
                .isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT setup_status FROM branches WHERE id = ?", String.class, branchId))
                .isEqualTo("SETUP_COMPLETED");
        UUID onboardingId = jdbc.queryForObject("SELECT id FROM branch_onboarding WHERE branch_id = ?", UUID.class, branchId);
        assertThat(jdbc.queryForObject("SELECT status FROM branch_onboarding WHERE id = ?", String.class, onboardingId))
                .isEqualTo("SUBMITTED");
        assertThat(jdbc.queryForObject("SELECT visit_status FROM branch_onboarding WHERE id = ?", String.class, onboardingId))
                .isEqualTo("NOT_REQUIRED");
        UUID subscriptionId = jdbc.queryForObject("SELECT subscription_id FROM branch_onboarding WHERE id = ?", UUID.class, onboardingId);
        assertThat(jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class, subscriptionId))
                .isEqualTo("PENDING");

        NotificationEvent ownerInvitation = applicationEvents.stream(NotificationEvent.class)
                .filter(event -> ownerEmail.equalsIgnoreCase(event.recipient()))
                .filter(event -> "HOSPITAL_OWNER_INVITATION".equals(event.templateCode()))
                .findFirst().orElseThrow();
        String ownerUrl = resolveInviteUrl(String.valueOf(ownerInvitation.templateParams().get("inviteUrl")));
        UUID ownerUserId = UUID.fromString(okData(mvc.perform(acceptRequest(ownerUrl, ownerEmail)))
                .path("userId").asText());
        String ownerToken = login(ownerEmail);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE branch_id = ? AND user_id = ?"
                        + " AND event_type = 'BRANCH_ADMIN_INVITE_AVAILABLE'", Integer.class, branchId, ownerUserId))
                .isEqualTo(1);
        JsonNode invitation = okData(postJson("/api/v1/owner/onboarding/" + onboardingId + "/invitation",
                ownerToken, body("email", adminEmail, "adminName", "Dr Test Admin")));
        assertThat(invitation.path("locked").asBoolean()).isFalse();
        assertThat(jdbc.queryForObject("SELECT admin_name FROM branch_onboarding WHERE id = ?", String.class, onboardingId))
                .isEqualTo("Dr Test Admin");
        NotificationEvent adminInvitation = adminInvitationEvent(adminEmail);
        String adminUrl = resolveInviteUrl(String.valueOf(adminInvitation.templateParams().get("inviteUrl")));
        okData(mvc.perform(acceptRequest(adminUrl, adminEmail)));
        assertThat(jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class, subscriptionId))
                .isEqualTo("PENDING");
        login(adminEmail);
        assertThat(jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class, subscriptionId))
                .isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("SELECT status FROM branches WHERE id = ?", String.class, branchId))
                .isEqualTo("ACTIVE");
    }

    @Test
    void superAdminHospitalProvisioningOwnerNotificationAndFirstAdminLoginFlow() throws Exception {
        Env env = onboardHospital(1);
        String hospitalCode = String.valueOf(java.util.concurrent.ThreadLocalRandom.current().nextInt(100_000, 1_000_000));
        String ownerEmail = "provisioned-owner-" + UUID.randomUUID() + "@example.test";
        String adminEmail = "provisioned-admin-" + UUID.randomUUID() + "@example.test";
        String idempotencyKey = UUID.randomUUID().toString();
        Map<String, Object> requestBody = body(
                "organizationId", env.organization(), "name", "Provisioned Hospital " + hospitalCode,
                "code", hospitalCode, "email", "hospital-" + hospitalCode + "@example.test",
                "phone", "9876543210", "addressLine1", "Provisioned campus",
                "city", "Pune", "state", "Maharashtra", "country", "India",
                "flow", "FLOW-02", "ownerEmail", ownerEmail,
                "branches", java.util.List.of(body("name", "Main Branch",
                        "code", "MAIN-" + hospitalCode, "planId", env.planId())));
        JsonNode provisioned = created(mvc.perform(post("/api/v1/super-admin/hospital-provisioning")
                .header(HttpHeaders.AUTHORIZATION, bearer(env.platformToken()))
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(requestBody))));

        UUID organizationId = UUID.fromString(provisioned.path("organizationId").asText());
        UUID branchId = UUID.fromString(provisioned.path("branchIds").get(0).asText());
        UUID subscriptionId = UUID.fromString(provisioned.path("subscriptionIds").get(0).asText());
        assertThat(jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class, subscriptionId))
                .isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("SELECT activation_workflow FROM subscriptions WHERE id = ?", String.class,
                subscriptionId)).isEqualTo("HOSPITAL_PROVISIONING_ADMIN_LOGIN");
        assertThat(jdbc.queryForObject("SELECT current_period_start FROM subscriptions WHERE id = ?",
                java.sql.Timestamp.class, subscriptionId)).isNull();
        UUID onboardingId = jdbc.queryForObject("SELECT id FROM branch_onboarding WHERE subscription_id = ?",
                UUID.class, subscriptionId);

        NotificationEvent ownerInvitation = applicationEvents.stream(NotificationEvent.class)
                .filter(event -> ownerEmail.equalsIgnoreCase(event.recipient()))
                .filter(event -> "HOSPITAL_OWNER_INVITATION".equals(event.templateCode()))
                .findFirst().orElseThrow(() -> new AssertionError("Hospital Owner invitation event was not published"));
        String ownerInviteUrl = resolveInviteUrl(String.valueOf(ownerInvitation.templateParams().get("inviteUrl")));
        JsonNode acceptedOwner = okData(mvc.perform(acceptRequest(ownerInviteUrl, ownerEmail)));
        UUID ownerUserId = UUID.fromString(acceptedOwner.path("userId").asText());
        String ownerToken = login(ownerEmail);
        assertThat(jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class, subscriptionId))
                .isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE organization_id = ? AND branch_id = ?"
                        + " AND user_id = ? AND event_type = 'BRANCH_ADMIN_INVITE_AVAILABLE' AND channel = 'IN_APP'",
                Integer.class, organizationId, branchId, ownerUserId)).isEqualTo(1);
        JsonNode ownerInbox = okData(getJson("/api/v1/notifications", ownerToken));
        assertThat(ownerInbox.path("content").findValuesAsText("eventType"))
                .contains("BRANCH_ADMIN_INVITE_AVAILABLE");

        JsonNode invitation = okData(postJson("/api/v1/owner/onboarding/" + onboardingId + "/invitation",
                ownerToken, body("email", adminEmail)));
        assertThat(invitation.path("locked").asBoolean()).isFalse();
        assertThat(jdbc.queryForObject("SELECT branch_id FROM hospital_owner_invitations WHERE id = ?", UUID.class,
                UUID.fromString(invitation.path("invitationId").asText()))).isEqualTo(branchId);
        NotificationEvent adminInvitation = adminInvitationEvent(adminEmail);
        String adminInviteUrl = resolveInviteUrl(String.valueOf(adminInvitation.templateParams().get("inviteUrl")));
        UUID adminUserId = UUID.fromString(okData(mvc.perform(acceptRequest(adminInviteUrl, adminEmail)))
                .path("userId").asText());
        assertThat(jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class, subscriptionId))
                .isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("SELECT last_login_at FROM users WHERE id = ?", java.sql.Timestamp.class,
                adminUserId)).isNull();

        login(adminEmail);
        java.sql.Timestamp startedAt = jdbc.queryForObject("SELECT current_period_start FROM subscriptions WHERE id = ?",
                java.sql.Timestamp.class, subscriptionId);
        assertThat(startedAt).isNotNull();
        assertThat(jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class, subscriptionId))
                .isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("SELECT status FROM branches WHERE id = ?", String.class, branchId))
                .isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("SELECT status FROM branch_onboarding WHERE id = ?", String.class, onboardingId))
                .isEqualTo("ACTIVATED");

        login(adminEmail);
        assertThat(jdbc.queryForObject("SELECT current_period_start FROM subscriptions WHERE id = ?",
                java.sql.Timestamp.class, subscriptionId)).isEqualTo(startedAt);
    }

    @Test
    void branchSetupRejectsEveryMissingRequiredField() throws Exception {
        Env env = onboardHospital(1);
        String ownerToken = provisionOwner(env);
        for (String field : java.util.List.of("branchName", "branchType", "phone", "addressLine1", "city",
                "state", "postalCode", "monthlyVisitsEstimate", "systemUsersEstimate", "planId")) {
            Map<String, Object> request = branchRequest(env, "Validation Wing", code(UUID.randomUUID()));
            request.remove(field);
            postJson("/api/v1/owner/onboarding", ownerToken, request)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("error.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("error.details[0]").value(field + ": "
                            + (field.equals("planId")
                            || field.equals("monthlyVisitsEstimate") || field.equals("systemUsersEstimate")
                            ? "must not be null" : "must not be blank")));
        }
    }

    // ------------------------------------------ Branch approval, owner invitation and activation

    @Test
    void onboardingInvitationIsLockedUntilApprovalAndRecipientIsImmutable() throws Exception {
        Env env = onboardHospital(1);
        String ownerToken = provisionOwner(env);
        String adminEmail = "admin-" + UUID.randomUUID() + "@example.test";
        Map<String, Object> request = branchRequest(env, "East Wing", code(UUID.randomUUID()));
        JsonNode onboarding = created(postJson("/api/v1/owner/onboarding", ownerToken, request));
        jdbc.update("UPDATE branch_onboarding SET owner_plan_decision = 'ACCEPT' WHERE id = ?",
                UUID.fromString(onboarding.path("id").asText()));
        UUID id = UUID.fromString(onboarding.path("id").asText());
        UUID branchId = UUID.fromString(onboarding.path("branchId").asText());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE event_type = 'BRANCH_REQUEST_CREATED' AND branch_id = ? AND user_id = ?",
                Integer.class, branchId, env.platformUserId())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE event_type = 'BRANCH_VISIT_REQUIRED' AND branch_id = ?",
                Integer.class, branchId)).isZero();
        JsonNode platformNotifications = okData(getJson("/api/v1/notifications", env.platformToken()));
        assertThat(platformNotifications.path("content").findValuesAsText("eventType"))
                .as("platform notification inbox: %s", platformNotifications)
                .contains("BRANCH_REQUEST_CREATED");
        assertThat(onboarding.path("status").asText()).isEqualTo("PENDING_APPROVAL");
        assertThat(onboarding.path("monthlyVisitsEstimate").asInt()).isEqualTo(1000);
        assertThat(onboarding.path("systemUsersEstimate").asInt()).isEqualTo(25);
        assertThat(onboarding.path("adminEmail").isNull()).isTrue();
        assertThat(jdbc.queryForObject("SELECT status FROM branches WHERE id = ?", String.class,
                UUID.fromString(onboarding.path("branchId").asText()))).isEqualTo("INACTIVE");
        postJson("/api/v1/owner/onboarding/" + id + "/invitation", ownerToken, body("email", adminEmail))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("error.code").value("INVITATION_LOCKED"));
        postJson("/api/v1/owner/onboarding/" + id + "/activate", ownerToken, null)
                .andExpect(status().isForbidden());
        JsonNode approved = approveBranch(env, id);
        assertThat(approved.path("invitationEligible").asBoolean()).isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE event_type = 'BRANCH_ADMIN_INVITE_AVAILABLE' AND branch_id = ?",
                Integer.class, branchId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE event_type = 'BRANCH_APPROVED' AND branch_id = ?",
                Integer.class, branchId)).isZero();
        UUID subscriptionId = UUID.fromString(approved.path("subscriptionId").asText());
        assertThat(jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class,
                subscriptionId)).isEqualTo("PENDING");
        JsonNode invitation = okData(postJson("/api/v1/owner/onboarding/" + id + "/invitation", ownerToken,
                body("email", adminEmail.toUpperCase())));
        assertThat(invitation.path("adminEmail").asText()).isEqualTo(adminEmail);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE event_type = 'BRANCH_ADMIN_INVITED' AND branch_id = ?",
                Integer.class, branchId)).isEqualTo(1);
        UUID invitationId = UUID.fromString(invitation.path("invitationId").asText());
        assertThat(jdbc.queryForObject("SELECT branch_id FROM hospital_owner_invitations WHERE id = ?",
                UUID.class, invitationId)).isEqualTo(UUID.fromString(onboarding.path("branchId").asText()));
        JsonNode replay = okData(postJson("/api/v1/owner/onboarding/" + id + "/invitation", ownerToken,
                body("email", "replacement@example.test")));
        assertThat(replay.path("invitationId").asText()).isEqualTo(invitationId.toString());
        assertThat(replay.path("adminEmail").asText()).isEqualTo(adminEmail);
    }

    @Test
    void patientAdmissionRequiresVisitWithoutDeclaredBedCapacity() throws Exception {
        Env env = onboardHospital(1);
        String ownerToken = provisionOwner(env);
        Map<String, Object> request = branchRequest(env, "Admissions Wing", code(UUID.randomUUID()));
        request.remove("bedCapacity");
        request.put("admitsPatients", true);

        JsonNode onboarding = created(postJson("/api/v1/owner/onboarding", ownerToken, request));
        assertThat(onboarding.path("bedCapacity").isNull()).isTrue();
        assertThat(onboarding.path("admitsPatients").asBoolean()).isTrue();
        assertThat(onboarding.path("visitRequired").asBoolean()).isTrue();
        UUID branchId = UUID.fromString(onboarding.path("branchId").asText());
        UUID ownerUserId = jdbc.queryForObject("SELECT id FROM users WHERE lower(email) = lower(?)",
                UUID.class, env.ownerEmail());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE event_type = 'BRANCH_REQUEST_CREATED'"
                        + " AND branch_id = ? AND user_id = ? AND channel = 'IN_APP'",
                Integer.class, branchId, env.platformUserId())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE event_type = 'BRANCH_VISIT_REQUIRED'"
                        + " AND branch_id = ? AND user_id = ? AND channel = 'IN_APP'",
                Integer.class, branchId, env.platformUserId())).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE event_type = 'BRANCH_VISIT_REQUIRED'"
                        + " AND branch_id = ? AND user_id = ? AND channel = 'IN_APP'",
                Integer.class, branchId, ownerUserId)).isEqualTo(1);
        JsonNode ownerInbox = okData(getJson("/api/v1/notifications", ownerToken));
        assertThat(ownerInbox.path("content").findValuesAsText("eventType"))
                .as("owner notification inbox: %s", ownerInbox)
                .contains("BRANCH_VISIT_REQUIRED");
        JsonNode platformInbox = okData(getJson("/api/v1/notifications", env.platformToken()));
        JsonNode requestAlert = null;
        for (JsonNode notification : platformInbox.path("content")) {
            if ("BRANCH_REQUEST_CREATED".equals(notification.path("eventType").asText())
                    && branchId.toString().equals(notification.path("branchId").asText())) {
                requestAlert = notification;
                break;
            }
        }
        assertThat(requestAlert).isNotNull();
        assertThat(java.util.Objects.requireNonNull(requestAlert).path("body").asText())
                .contains("site visit is required");
    }

    @Test
    void failedPaymentKeepsInvitationLocked() throws Exception {
        Env env = onboardHospital(1);
        String ownerToken = provisionOwner(env);
        JsonNode onboarding = created(postJson("/api/v1/owner/onboarding", ownerToken,
                branchRequest(env, "West Wing", code(UUID.randomUUID()))));
        UUID onboardingId = UUID.fromString(onboarding.path("id").asText());
        // Existing legacy pending-payment records remain supported.
        jdbc.update("UPDATE branch_onboarding SET status = 'PENDING_PAYMENT' WHERE id = ?", onboardingId);
        JsonNode payment = created(postJson("/api/v1/owner/onboarding/" + onboardingId + "/payment",
                ownerToken, null));

        paymentService.completeFromGateway(new SaasPaymentWebhookRequest(
                UUID.fromString(payment.path("paymentId").asText()), payment.path("paymentReference").asText(),
                "FAILED", "05", "GWREQ-" + UUID.randomUUID()));

        assertThat(jdbc.queryForObject("SELECT status FROM branch_onboarding WHERE id = ?", String.class,
                onboardingId)).isEqualTo("PAYMENT_FAILED");
        postJson("/api/v1/owner/onboarding/" + onboardingId + "/invitation", ownerToken, body("email", "pending@example.test"))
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
        Map<String, Object> request = branchRequest(env, "Block A", branchCode);
        JsonNode onboarding = created(postJson("/api/v1/owner/onboarding", ownerToken, request));
        postJson("/api/v1/owner/onboarding", ownerToken, branchRequest(env, "Block B", branchCode))
                .andExpect(status().isConflict()).andExpect(jsonPath("error.code").value("BRANCH_CODE_ALREADY_EXISTS"));
        UUID id = UUID.fromString(onboarding.path("id").asText());
        jdbc.update("UPDATE branch_onboarding SET owner_plan_decision = 'ACCEPT' WHERE id = ?", id);
        approveBranch(env, id);
        postJson("/api/v1/owner/onboarding/" + id + "/invitation", ownerToken, body("email", env.ownerEmail()))
                .andExpect(status().isConflict()).andExpect(jsonPath("error.code").value("USER_EMAIL_EXISTS"));
    }

    @Test
    void firstHospitalAdminLoginStartsOnlyItsApprovedBranchSubscription() throws Exception {
        Env env = onboardHospital(1);
        String ownerToken = provisionOwner(env);
        String adminEmail = "branch-admin-" + UUID.randomUUID() + "@example.test";
        Map<String, Object> request = branchRequest(env, "Login Start Wing", code(UUID.randomUUID()));
        JsonNode onboarding = created(postJson("/api/v1/owner/onboarding", ownerToken, request));
        UUID id = UUID.fromString(onboarding.path("id").asText());
        jdbc.update("UPDATE branch_onboarding SET owner_plan_decision = 'ACCEPT' WHERE id = ?", id);

        JsonNode approved = approveBranch(env, id);
        UUID subscriptionId = UUID.fromString(approved.path("subscriptionId").asText());
        assertThat(jdbc.queryForObject("SELECT activation_workflow FROM subscriptions WHERE id = ?", String.class,
                subscriptionId)).isEqualTo("OWNER_BRANCH_ONBOARDING_ADMIN_LOGIN");

        okData(postJson("/api/v1/owner/onboarding/" + id + "/invitation", ownerToken,
                body("email", adminEmail)));
        NotificationEvent invitationEmail = adminInvitationEvent(adminEmail);
        String invitationUrl = resolveInviteUrl(String.valueOf(invitationEmail.templateParams().get("inviteUrl")));
        UUID adminUserId = UUID.fromString(okData(mvc.perform(acceptRequest(
                invitationUrl, adminEmail)))
                .path("userId").asText());
        assertThat(jdbc.queryForObject("SELECT last_login_at FROM users WHERE id = ?", java.sql.Timestamp.class,
                adminUserId)).isNull();

        assertThat(jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class, subscriptionId))
                .isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("SELECT start_at FROM subscriptions WHERE id = ?", java.sql.Timestamp.class,
                subscriptionId)).isNull();

        login(adminEmail);
        java.sql.Timestamp startedAt = jdbc.queryForObject("SELECT start_at FROM subscriptions WHERE id = ?",
                java.sql.Timestamp.class, subscriptionId);
        assertThat(startedAt).isNotNull();
        assertThat(jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class, subscriptionId))
                .isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("SELECT status FROM branches WHERE id = ?", String.class,
                UUID.fromString(onboarding.path("branchId").asText()))).isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("SELECT status FROM branch_onboarding WHERE id = ?", String.class, id))
                .isEqualTo("ACTIVATED");
        login(adminEmail);
        assertThat(jdbc.queryForObject("SELECT start_at FROM subscriptions WHERE id = ?", java.sql.Timestamp.class,
                subscriptionId)).isEqualTo(startedAt);
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM notifications n
                WHERE n.event_type = 'BRANCH_SUBSCRIPTION_STARTED'
                  AND n.organization_id = ? AND n.branch_id = ?
                  AND n.user_id = (SELECT created_by FROM branch_onboarding WHERE id = ?)
                """, Integer.class, env.organization(),
                UUID.fromString(onboarding.path("branchId").asText()), id)).isEqualTo(1);
    }

    @Test
    void approvalUnlocksOwnerInviteAndFirstAdminLoginActivatesWithoutPayment() throws Exception {
        Env env = onboardHospital(1);
        String ownerToken = provisionOwner(env);
        String adminEmail = "approved-branch-admin-" + UUID.randomUUID() + "@example.test";
        Map<String, Object> request = branchRequest(env, "Approved Wing", code(UUID.randomUUID()));
        JsonNode onboarding = created(postJson("/api/v1/owner/onboarding", ownerToken, request));
        UUID onboardingId = UUID.fromString(onboarding.path("id").asText());
        UUID branchId = UUID.fromString(onboarding.path("branchId").asText());
        assertThat(onboarding.path("visitRequired").asBoolean()).isFalse();
        jdbc.update("UPDATE branch_onboarding SET owner_plan_decision = 'ACCEPT' WHERE id = ?", onboardingId);

        JsonNode approved = okData(postJson("/api/v1/owner/onboarding/" + onboardingId + "/approve",
                env.platformToken(), null));
        UUID subscriptionId = UUID.fromString(approved.path("subscriptionId").asText());
        assertThat(approved.path("status").asText()).isEqualTo("APPROVED");
        assertThat(approved.path("invitationEligible").asBoolean()).isTrue();
        assertThat(jdbc.queryForObject("SELECT status FROM branches WHERE id = ?", String.class, branchId))
                .isEqualTo("INACTIVE");
        assertThat(jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class, subscriptionId))
                .isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("SELECT start_at FROM subscriptions WHERE id = ?", java.sql.Timestamp.class,
                subscriptionId)).isNull();

        JsonNode alerts = okData(getJson("/api/v1/owner/alerts", ownerToken));
        assertThat(alerts.path("alerts").findValuesAsText("title"))
                .contains("Hospital Admin invitation available - Approved Wing");
        assertThat(alerts.path("alerts").findValuesAsText("title"))
                .noneMatch(title -> title.startsWith("Subscription pending - Approved Wing"));

        MvcResult inviteResult = postJson("/api/v1/owner/onboarding/" + onboardingId + "/invitation",
                ownerToken, body("email", adminEmail)).andReturn();
        assertThat(inviteResult.getResponse().getStatus())
                .withFailMessage("Invitation endpoint failed: %s", inviteResult.getResponse().getContentAsString())
                .isEqualTo(200);
        JsonNode inviteStatus = data(inviteResult);
        assertThat(inviteStatus.path("locked").asBoolean()).isFalse();
        assertThat(inviteStatus.path("invitationId").isNull()).isFalse();
        assertThat(jdbc.queryForObject("SELECT branch_id FROM hospital_owner_invitations WHERE id = ?", UUID.class,
                UUID.fromString(inviteStatus.path("invitationId").asText()))).isEqualTo(branchId);

        NotificationEvent invitationEmail = adminInvitationEvent(adminEmail);
        String inviteUrl = resolveInviteUrl(String.valueOf(invitationEmail.templateParams().get("inviteUrl")));
        JsonNode acceptedInvite = okData(mvc.perform(acceptRequest(inviteUrl, adminEmail)));
        UUID adminUserId = UUID.fromString(acceptedInvite.path("userId").asText());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE event_type = 'BRANCH_ADMIN_ACCOUNT_SETUP' AND branch_id = ?",
                Integer.class, branchId)).isEqualTo(1);

        assertThat(jdbc.queryForObject("SELECT status FROM branches WHERE id = ?", String.class, branchId))
                .isEqualTo("INACTIVE");
        assertThat(jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class, subscriptionId))
                .isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("SELECT last_login_at FROM users WHERE id = ?", java.sql.Timestamp.class,
                adminUserId)).isNull();

        login(adminEmail);
        java.sql.Timestamp startedAt = jdbc.queryForObject("SELECT start_at FROM subscriptions WHERE id = ?",
                java.sql.Timestamp.class, subscriptionId);
        assertThat(startedAt).isNotNull();
        assertThat(jdbc.queryForObject("SELECT current_period_start FROM subscriptions WHERE id = ?",
                java.sql.Timestamp.class, subscriptionId)).isEqualTo(startedAt);
        assertThat(jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class, subscriptionId))
                .isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("SELECT status FROM branches WHERE id = ?", String.class, branchId))
                .isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("SELECT status FROM branch_onboarding WHERE id = ?", String.class, onboardingId))
                .isEqualTo("ACTIVATED");

        login(adminEmail);
        assertThat(jdbc.queryForObject("SELECT start_at FROM subscriptions WHERE id = ?", java.sql.Timestamp.class,
                subscriptionId)).isEqualTo(startedAt);
    }

    @Test
    void notInterestedMarksOnboardingIncompleteAndBlocksPayment() throws Exception {
        Env env = onboardHospital(1);
        String ownerToken = provisionOwner(env);
        JsonNode onboarding = created(postJson("/api/v1/owner/onboarding", ownerToken,
                branchRequest(env, "Not Interested Wing", code(UUID.randomUUID()))));
        UUID id = UUID.fromString(onboarding.path("id").asText());

        JsonNode updated = okData(postJson("/api/v1/owner/onboarding/management/" + id + "/client-interest",
                env.platformToken(), body("interested", false, "reason", "Client deferred the project")));
        assertThat(updated.path("clientInterestStatus").asText()).isEqualTo("NOT_INTERESTED");
        assertThat(updated.path("onboardingStatus").asText()).isEqualTo("INCOMPLETE");
        assertThat(jdbc.queryForObject("SELECT client_interest_reason FROM branch_onboarding WHERE id = ?",
                String.class, id)).isEqualTo("Client deferred the project");

        postJson("/api/v1/owner/onboarding/" + id + "/payment", ownerToken, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("error.code").value("ONBOARDING_INCOMPLETE"));
    }

    @Test
    void capacityMismatchCannotBeReportedWithoutAPlanRecommendation() throws Exception {
        Env env = onboardHospital(1);
        String ownerToken = provisionOwner(env);
        jdbc.update("UPDATE plans SET monthly_visit_limit = 500, user_limit = 10 WHERE id = ?", env.planId());

        Map<String, Object> request = branchRequest(env, "Capacity Review Wing", code(UUID.randomUUID()));
        JsonNode onboarding = created(postJson("/api/v1/owner/onboarding", ownerToken, request));
        UUID id = UUID.fromString(onboarding.path("id").asText());
        assertThat(onboarding.path("visitRequired").asBoolean()).isTrue();

        okData(postJson("/api/v1/owner/onboarding/" + id + "/schedule-visit", env.platformToken(),
                body("visitDate", java.time.LocalDate.now().plusDays(1).toString(),
                        "assignedVerificationPerson", "Site verifier")));
        postJson("/api/v1/owner/onboarding/" + id + "/complete-visit", env.platformToken(),
                body("verificationReport", "Capacity verified at site"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("error.code").value("PLAN_RECOMMENDATION_REQUIRED"));

        UUID recommendedPlanId = UUID.randomUUID();
        jdbc.update("INSERT INTO plans (id,name,code,billing_cycle,price,currency_code,trial_days,monthly_visit_limit,user_limit,status,"
                        + "created_at,updated_at) VALUES (?, 'Enterprise', ?, 'MONTHLY', 500.0000, 'INR', 0, 2000, 100, 'ACTIVE', now(), now())",
                recommendedPlanId, "ENT-" + code(recommendedPlanId));
        JsonNode completed = okData(postJson("/api/v1/owner/onboarding/" + id + "/complete-visit",
                env.platformToken(), body("verificationReport", "Capacity verified at site",
                        "recommendedPlanId", recommendedPlanId)));
        assertThat(completed.path("planRecommendationStatus").asText()).isEqualTo("PENDING_OWNER_CONFIRMATION");
        assertThat(completed.path("recommendedPlanId").asText()).isEqualTo(recommendedPlanId.toString());
    }

    @Test
    void specialSetupWithoutAdmissionOrUsageLimitExcessDoesNotRequireVisit() throws Exception {
        Env env = onboardHospital(1);
        String ownerToken = provisionOwner(env);
        Map<String, Object> request = branchRequest(env, "Special Verification Wing", code(UUID.randomUUID()));
        request.put("setupType", "SPECIAL");
        request.put("bedCapacity", 120);
        JsonNode onboarding = created(postJson("/api/v1/owner/onboarding", ownerToken, request));
        UUID id = UUID.fromString(onboarding.path("id").asText());
        UUID branchId = UUID.fromString(onboarding.path("branchId").asText());
        assertThat(onboarding.path("visitRequired").asBoolean()).isFalse();
        jdbc.update("UPDATE branch_onboarding SET owner_plan_decision = 'ACCEPT' WHERE id = ?", id);

        // Optional visits can still be scheduled by Super Admin when desired.
        okData(postJson("/api/v1/owner/onboarding/" + id + "/schedule-visit", env.platformToken(),
                body("visitDate", java.time.LocalDate.now().plusDays(1).toString(),
                        "assignedVerificationPerson", "Site verifier", "notes", "Optional capacity check")));
        JsonNode completed = okData(postJson("/api/v1/owner/onboarding/" + id + "/complete-visit",
                env.platformToken(), body("verificationReport", "Beds inspected", "notes", "Verified at site",
                        "recommendedPlanId", env.planId())));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE event_type IN ('BRANCH_VISIT_SCHEDULED', 'SITE_VISIT_RECOMMENDATION_SUBMITTED') AND branch_id = ?",
                Integer.class, branchId)).isEqualTo(2);
        assertThat(completed.path("verifiedCapacity").isNull()).isTrue();
        assertThat(completed.path("verificationReport").asText()).isEqualTo("Beds inspected");
        assertThat(completed.path("assignedVerificationPerson").asText()).isEqualTo("Site verifier");
        assertThat(completed.path("recommendedPlanId").asText()).isEqualTo(env.planId().toString());
        JsonNode ownerOnboarding = okData(getJson("/api/v1/owner/onboarding", ownerToken)).get(0);
        assertThat(ownerOnboarding.path("visitStatus").asText()).isEqualTo("COMPLETED");
        JsonNode approved = okData(postJson("/api/v1/owner/onboarding/" + id + "/approve", env.platformToken(), null));
        assertThat(approved.path("status").asText()).isEqualTo("APPROVED");
        assertThat(approved.path("invitationEligible").asBoolean()).isTrue();
        assertThat(jdbc.queryForObject("SELECT status FROM branches WHERE id = ?", String.class,
                UUID.fromString(approved.path("branchId").asText()))).isEqualTo("INACTIVE");
    }

    @Test
    void customPlanRecommendationIsBranchScopedAndOwnerAcceptanceIsRecorded() throws Exception {
        Env env = onboardHospital(1);
        String ownerToken = provisionOwner(env);
        jdbc.update("UPDATE plans SET monthly_visit_limit = 500, user_limit = 10 WHERE id = ?", env.planId());
        JsonNode onboarding = created(postJson("/api/v1/owner/onboarding", ownerToken,
                branchRequest(env, "Custom Wing", code(UUID.randomUUID()))));
        UUID id = UUID.fromString(onboarding.path("id").asText());

        okData(postJson("/api/v1/owner/onboarding/" + id + "/schedule-visit", env.platformToken(),
                body("visitDate", java.time.LocalDate.now().plusDays(1).toString(),
                        "assignedVerificationPerson", "Custom plan verifier")));
        JsonNode customPlan = created(postJson("/api/v1/super-admin/onboarding/" + id + "/custom-plan",
                env.platformToken(), body("name", "Custom Wing Plan", "description", "Custom Wing package",
                        "price", 250.50, "billingDuration", "MONTHLY", "durationMonths", 1,
                        "includedFeatures", List.of(), "customFeaturesLimits", Map.of(),
                        "terms", "Custom Wing Plan terms")));
        JsonNode report = okData(postJson("/api/v1/super-admin/onboarding/" + id + "/submit-site-visit",
                env.platformToken(), body("report", "Custom package discussed with the hospital",
                        "customPlanId", customPlan.path("id").asText())));

        UUID customPlanId = UUID.fromString(customPlan.path("id").asText());
        assertThat(report.path("siteVisitCustomPlan").path("name").asText()).isEqualTo("Custom Wing Plan");
        assertThat(report.path("recommendedPlanSnapshot").path("id").asText()).isEqualTo(customPlanId.toString());
        assertThat(report.path("organizationId").asText()).isEqualTo(env.organization().toString());
        assertThat(report.path("branchId").asText()).isEqualTo(onboarding.path("branchId").asText());

        okData(mvc.perform(post("/api/v1/owner/onboarding/" + id + "/plan-recommendation/confirm")
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken)).with(tenantHost(ownerToken))
                .param("accepted", "true")));
        assertThat(jdbc.queryForObject("SELECT owner_plan_decision FROM branch_onboarding WHERE id = ?",
                String.class, id)).isEqualTo("ACCEPT");
        assertThat(jdbc.queryForObject("SELECT plan_recommendation_status FROM branch_onboarding WHERE id = ?",
                String.class, id)).isEqualTo("ACCEPTED");
    }

    @Test
    void visitMeteringCountsIndependentAndFollowUpConsultationsButExcludesAmendmentsAndDuplicates()
            throws Exception {
        Env env = onboardHospital(1);
        UUID branchId = env.branchA();
        UUID doctorId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        // An active, current branch-level subscription.
        UUID subscriptionId = UUID.randomUUID();
        String subscriptionCode = "SUB-TEST-" + subscriptionId.toString().substring(0, 8);
        jdbc.update("INSERT INTO subscriptions (id,organization_id,branch_id,plan_id,code,status,start_at,"
                        + "current_period_start,current_period_end,price_snapshot,currency_code,created_at,updated_at)"
                        + " VALUES (?,?,?,?, ?, 'ACTIVE', now(), now(), now() + interval '30 days', 100.0000, 'INR', now(), now())",
                subscriptionId, env.organization(), branchId, env.planId(), subscriptionCode);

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
        mvc.perform(get("/api/v1/owner/dashboard").header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .with(tenantHost(adminToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("error.code").value("ACCESS_DENIED"));
    }

    @Test
    void ownerCannotAccessAnotherHospitalsOnboarding() throws Exception {
        Env first = onboardHospital(1);
        String firstOwner = provisionOwner(first);
        JsonNode onboarding = created(postJson("/api/v1/owner/onboarding", firstOwner,
                branchRequest(first, "Secret Wing", code(UUID.randomUUID()))));
        UUID onboardingId = UUID.fromString(onboarding.path("id").asText());

        Env second = onboardHospital(1);
        String secondOwner = provisionOwner(second);
        mvc.perform(get("/api/v1/owner/onboarding/" + onboardingId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(secondOwner)).with(tenantHost(secondOwner)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("error.code").value("ORGANIZATION_ACCESS_DENIED"));
        // The second hospital's onboarding list never leaks the first hospital's records.
        JsonNode listing = okData(getJson("/api/v1/owner/onboarding", secondOwner));
        assertThat(listing.size()).isEqualTo(1);
    }

    // ------------------------------------------------------------------------------------ helpers

    private Map<String, Object> branchRequest(Env env, String name, String branchCode) {
        return body("organizationId", env.organization(), "branchName", name, "branchCode", branchCode,
                "branchType", "GENERAL", "phone", "9876543210", "email", "hospital@example.test",
                "addressLine1", "Test campus",
                "city", "Pune", "state", "Maharashtra", "postalCode", "411001", "bedCapacity", 80,
                "admitsPatients", false,
                "monthlyVisitsEstimate", 1000, "systemUsersEstimate", 25,
                "visitContactName", "Test contact", "visitContactMobile", "9876543210", "planId", env.planId());
    }

    private void addPlanCapacity(UUID planId, int capacity) {
        UUID featureId = UUID.randomUUID();
        jdbc.update("INSERT INTO features (id,code,name,status,created_at,updated_at)"
                        + " VALUES (?, ?, 'Bed capacity', 'ACTIVE', now(), now())",
                featureId, "BED-CAPACITY-" + code(featureId));
        jdbc.update("INSERT INTO plan_features (id,plan_id,feature_id,enabled,limits_json,created_at,updated_at)"
                        + " VALUES (?, ?, ?, true, CAST(? AS jsonb), now(), now())",
                UUID.randomUUID(), planId, featureId, "{\"bedCapacity\":" + capacity + "}");
    }

    private JsonNode approveBranch(Env env, UUID id) throws Exception {
        JsonNode approved = okData(postJson("/api/v1/owner/onboarding/" + id + "/approve",
                env.platformToken(), null));
        assertThat(approved.path("status").asText()).isEqualTo("APPROVED");
        assertThat(approved.path("activatedAt").isNull()).isTrue();
        return approved;
    }

    private NotificationEvent adminInvitationEvent(String email) {
        return applicationEvents.stream(NotificationEvent.class)
                .filter(event -> email.equalsIgnoreCase(event.recipient()))
                .filter(event -> "HOSPITAL_ADMIN_INVITATION".equals(event.templateCode()))
                .findFirst().orElseThrow(() -> new AssertionError("Admin invitation email event was not published"));
    }

private record Env(UUID organization, UUID planId, UUID branchA, UUID branchB, UUID platformUserId,
                   String platformToken, String ownerEmail) { }

    private Env onboardHospital(int branchCount) throws Exception {
        UUID superAdmin = UUID.randomUUID();
        UUID planId = UUID.randomUUID();
        String platformEmail = "platform-" + superAdmin + "@example.test";
        // Platform operator: organization_id stays NULL (V27) so no dummy hospital tenant is invented.
        jdbc.update("INSERT INTO users (id,organization_id,first_name,last_name,email,status,account_status,created_at,updated_at)"
                        + " VALUES (?, NULL, 'Platform', 'Administrator', ?, 'ACTIVE', 'ACTIVE', now(), now())",
                superAdmin, platformEmail);
        jdbc.update("INSERT INTO user_credentials (id,user_id,password_hash,failed_attempts,password_changed_at,"
                        + " must_change_password,created_at,updated_at) VALUES (?, ?, ?, 0, now(), false, now(), now())",
                UUID.randomUUID(), superAdmin, encoder.encode(PASSWORD));
        jdbc.update("INSERT INTO user_roles (id,user_id,role_id,organization_id,branch_id,status,assigned_at,assigned_by)"
                        + " VALUES (?, ?, ?, NULL, NULL, 'ACTIVE', now(), ?)",
                UUID.randomUUID(), superAdmin, platformSuperAdminRole(), superAdmin);

        String platformToken = login(platformEmail);
        UUID organization = UUID.fromString(created(postJson("/api/v1/organizations", platformToken,
                body("name", "City General Hospital " + code(superAdmin), "code", code(UUID.randomUUID()),
                        "email", "hospital@example.test", "timezone", "UTC", "currencyCode", "INR", "status", "ACTIVE")))
                .path("id").asText());
        String hospitalSlug = jdbc.queryForObject("SELECT slug FROM organizations WHERE id = ?", String.class, organization);
        jdbc.update("INSERT INTO hospital_urls (id, organization_id, url_slug, full_url, status, activated_at, created_at, updated_at)"
                        + " VALUES (?, ?, ?, ?, 'ACTIVE', now(), now(), now())",
                UUID.randomUUID(), organization, hospitalSlug, "http://" + hospitalSlug + ".localhost:5173");

        jdbc.update("INSERT INTO plans (id,name,code,billing_cycle,price,currency_code,trial_days,status,"
                        + " created_at,updated_at) VALUES (?, 'Standard', ?, 'MONTHLY', 100.0000, 'INR', 0, 'ACTIVE',"
                        + " now(), now())", planId, "STD-" + code(UUID.randomUUID()));
        addPlanCapacity(planId, 100);

        UUID branchA = createBranch(platformToken, organization, "Main Campus");
        UUID branchB = branchCount > 1 ? createBranch(platformToken, organization, "North Campus") : branchA;

        // FLOW-1: authorized branch onboarding records unlock owner invitations.
        UUID onboardingA = UUID.randomUUID();
        jdbc.update("INSERT INTO branch_onboarding (id, organization_id, branch_id, plan_id, status, branch_name_snapshot, currency_code, visit_status, visit_required, plan_recommendation_status, client_interest_status, onboarding_status, request_source, created_at, updated_at) VALUES (?, ?, ?, ?, 'APPROVED', ?, 'INR', 'COMPLETED', false, 'NONE', 'INTERESTED', 'IN_PROGRESS', 'SUPER_ADMIN_ONBOARDING', now(), now())",
                onboardingA, organization, branchA, planId, "Main Campus");
        if (branchCount > 1) {
            UUID onboardingB = UUID.randomUUID();
            jdbc.update("INSERT INTO branch_onboarding (id, organization_id, branch_id, plan_id, status, branch_name_snapshot, currency_code, visit_status, visit_required, plan_recommendation_status, client_interest_status, onboarding_status, request_source, created_at, updated_at) VALUES (?, ?, ?, ?, 'APPROVED', ?, 'INR', 'COMPLETED', false, 'NONE', 'INTERESTED', 'IN_PROGRESS', 'SUPER_ADMIN_ONBOARDING', now(), now())",
                    onboardingB, organization, branchB, planId, "North Campus");
        }

        String ownerEmail = "owner-" + UUID.randomUUID() + "@example.test";
        return new Env(organization, planId, branchA, branchB, superAdmin, platformToken, ownerEmail);
    }

    /** Lazily ensures the single platform SUPER_ADMIN role exists (uq_roles_platform_code keeps one row per code). */
    private UUID platformSuperAdminRole() {
        List<UUID> existing = jdbc.query(
                "SELECT id FROM roles WHERE code = 'SUPER_ADMIN' AND organization_id IS NULL",
                (rs, rowNum) -> UUID.fromString(rs.getString(1)));
        if (!existing.isEmpty()) {
            return existing.get(0);
        }
        UUID role = UUID.randomUUID();
        jdbc.update("INSERT INTO roles (id,organization_id,code,name,scope_type,system_role,status,created_at,updated_at)"
                        + " VALUES (?, NULL, 'SUPER_ADMIN', 'Super Administrator', 'PLATFORM', true, 'ACTIVE', now(), now())",
                role);
        return role;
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
        JsonNode accepted = okData(mvc.perform(acceptRequest(invitation.path("inviteUrl").asText(), email)));
        return UUID.fromString(accepted.path("userId").asText());
    }

    private MockHttpServletRequestBuilder acceptRequest(String inviteUrl, String email) throws Exception {
        java.net.URI uri = java.net.URI.create(inviteUrl);
        return post("/api/v1/invitations/accept").contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.HOST, uri.getAuthority())
                .with(request -> {
                    request.setServerName(uri.getHost());
                    if (uri.getPort() != -1) request.setServerPort(uri.getPort());
                    return request;
                })
                .content(mapper.writeValueAsString(body("token", tokenFrom(inviteUrl), "email", email,
                        "firstName", "Invited", "lastName", "Recipient", "password", PASSWORD)));
    }

    private String login(String email) throws Exception {
        var request = post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .with(servletRequest -> {
                    String slug = jdbc.query("SELECT o.slug FROM users u JOIN organizations o ON o.id = u.organization_id WHERE lower(u.email) = lower(?)",
                            rs -> rs.next() ? rs.getString(1) : null, email);
                    if (slug != null) {
                        servletRequest.setServerName(slug + ".localhost");
                        servletRequest.addHeader(HttpHeaders.HOST, slug + ".localhost:5173");
                    }
                    return servletRequest;
                })
                .content(mapper.writeValueAsString(body("email", email, "password", PASSWORD)))
                .with(servletRequest -> {
                    // Keep unrelated integration-test logins out of the same rate-limit bucket.
                    servletRequest.setRemoteAddr("198.51.100." + java.util.concurrent.ThreadLocalRandom.current().nextInt(1, 255));
                    return servletRequest;
                });
        return okData(mvc.perform(request)).path("accessToken").asText();
    }

    private ResultActions postJson(String url, String token, Map<String, Object> payload) throws Exception {
        var request = post(url).contentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, bearer(token));
            request.with(tenantHost(token));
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
            request.with(tenantHost(token));
        }
        for (int index = 0; index + 1 < params.length; index += 2) {
            request.param(params[index], params[index + 1]);
        }
        return mvc.perform(request);
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor tenantHost(String token) {
        return request -> {
            String[] jwt = token.split("\\.");
            if (jwt.length != 3) return request;
            try {
                JsonNode claims = mapper.readTree(java.util.Base64.getUrlDecoder().decode(jwt[1]));
                String organizationId = claims.path("organizationId").asText(null);
                if (organizationId != null && !organizationId.isBlank()) {
                    String slug = jdbc.queryForObject("SELECT slug FROM organizations WHERE id = ?",
                            String.class, UUID.fromString(organizationId));
                    request.setServerName(slug + ".localhost");
                    request.addHeader(HttpHeaders.HOST, slug + ".localhost:5173");
                }
            } catch (Exception ignored) {
                // Leave malformed tokens to the normal authentication path.
            }
            return request;
        };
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

    private String resolveInviteUrl(String inviteUrl) {
        var matcher = java.util.regex.Pattern.compile("__HMS_INVITATION_URL_([0-9a-fA-F-]{36})__")
                .matcher(inviteUrl == null ? "" : inviteUrl);
        if (matcher.matches()) {
            return invitationService.transientInviteUrl(UUID.fromString(matcher.group(1)));
        }
        return inviteUrl;
    }

    private static String tokenFrom(String inviteUrl) {
        var matcher = java.util.regex.Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(inviteUrl == null ? "" : inviteUrl);
        if (!matcher.find()) {
            throw new IllegalStateException("Invitation URL did not contain a token: " + inviteUrl);
        }
        return matcher.group(1);
    }
}

