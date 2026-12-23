package com.hms.modules.staff;

import com.hms.testing.PostgresTestDatabase;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * HOSPITAL_ADMIN Staff &amp; Login Account Management end-to-end suite through the real REST
 * controllers against a disposable PostgreSQL database.
 *
 * <p>Exercises the happy paths (onboarding, invitation acceptance, directory/profile, access
 * control, role change, shift scheduling, documents, checklist, dashboard, audit history) and the
 * mandatory negative security scenarios: authentication, RBAC, branch isolation, tenant isolation,
 * privileged-role escalation, privileged-target and self-management guards, single-use/expiry
 * invitation tokens and secret non-exposure.</p>
 */
@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=none", "logging.level.root=WARN",
        "hms.rate-limit.enabled=false"})
@AutoConfigureMockMvc
@EnabledIf("databaseAvailable")
class HospitalAdminStaffManagementIntegrationTests {

    static boolean databaseAvailable() { return PostgresTestDatabase.available(); }
    @DynamicPropertySource static void database(DynamicPropertyRegistry properties) { PostgresTestDatabase.configure(properties); }

    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired PasswordEncoder encoder;

    private static final String PASSWORD = "Staff-security-password-42";
    private static final Pattern TOKEN = Pattern.compile("token=([A-Za-z0-9_-]+)");

    // ------------------------------------------------------------------ onboarding + invitation

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"DOCTOR", "LABORATORY_STAFF", "RECEPTIONIST", "RADIOLOGY_STAFF"})
    void extendedWizardCreatesActivatesAndIsolatesEachRole(String role) throws Exception {
        Env env = withOwner(onboardHospital(2));
        String admin = provisionAdministrator(env, env.branchA());
        String email = "wizard-" + UUID.randomUUID() + "@example.test";
        Map<String, Object> details = professionalDetails(role);
        Map<String, Object> payload = body("firstName", " Asha ", "lastName", "Shah", "email", email,
                "phone", "+919876543210", "roleCode", role, "branchId", env.branchA(),
                "professionalDetails", details, "sendInvitation", false, "requestKey", UUID.randomUUID());
        JsonNode result = created(postJson("/api/v1/staff/onboarding", admin, payload));
        UUID staffId = UUID.fromString(result.path("staffId").asText());
        assertThat(result.path("invitationStatus").asText()).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("select employee_code from users where id = ?", String.class, staffId)).startsWith("EMP-");
        assertThat(jdbc.queryForObject("select first_name from users where id = ?", String.class, staffId)).isEqualTo("Asha");
        JsonNode replay = created(postJson("/api/v1/staff/onboarding", admin, payload));
        assertThat(replay.path("staffId").asText()).isEqualTo(staffId.toString());
        assertThat(jdbc.queryForObject("select count(*) from users where email = ?", Integer.class, email)).isEqualTo(1);
        JsonNode professional = okData(getJson("/api/v1/staff/" + staffId + "/professional-details", admin));
        assertThat(professional.path("details").path("qualification").asText()).isEqualTo("Approved qualification");
        boolean clinical = role.equals("DOCTOR") || role.equals("RADIOLOGY_STAFF");
        assertThat(professional.path("credentialStatus").asText()).isEqualTo(clinical ? "UNVERIFIED" : "NOT_APPLICABLE");
        if (role.equals("DOCTOR")) {
            assertThat(jdbc.queryForObject("select qualification from doctor_profiles where user_id = ?", String.class, staffId)).isEqualTo("Approved qualification");
        }
        String otherBranchAdmin = provisionAdministrator(env, env.branchB());
        getJson("/api/v1/staff/" + staffId + "/professional-details", otherBranchAdmin).andExpect(status().isForbidden());
        Env other = onboardHospital(1);
        String otherAdmin = provisionAdministrator(other, other.branchA());
        getJson("/api/v1/staff/" + staffId + "/professional-details", otherAdmin).andExpect(status().isForbidden());
        Map<String, Object> denied = new LinkedHashMap<>(payload);
        denied.put("branchId", env.branchB()); denied.put("email", "denied-" + email); denied.put("requestKey", UUID.randomUUID());
        postJson("/api/v1/staff/onboarding", admin, denied).andExpect(status().isForbidden());
        String invitationId = result.path("invitationId").asText();
        okData(postJson("/api/v1/staff/invitations/" + invitationId + "/resend", admin, body()));
        String raw = staffInviteToken(email);
        okData(postJson("/api/v1/staff/invitations/accept", null, body("token", raw, "password", PASSWORD)));
        String staffToken = login(email);
        assertThat(strings(okData(getJson("/api/v1/me", staffToken)).path("roles"))).contains(role);
        getJson("/api/v1/staff/directory", staffToken).andExpect(status().isForbidden());
        if (clinical) {
            assertThat(jdbc.queryForObject("select credential_status from staff_professional_details where user_id = ?", String.class, staffId)).isEqualTo("UNVERIFIED");
        }
        assertThat(jdbc.queryForObject("select count(*) from audit_logs where entity_id = ?", Integer.class, staffId)).isGreaterThan(0);
        postJson("/api/v1/staff/invitations/accept", null, body("token", raw, "password", PASSWORD)).andExpect(status().isBadRequest());
    }

    @Test void invalidProfessionalDataAndDuplicateRegistrationRollBackEntireAccount() throws Exception {
        Env env = onboardHospital(1);
        String admin = provisionAdministrator(env, env.branchA());
        Map<String, Object> details = professionalDetails("DOCTOR");
        Map<String, Object> payload = body("firstName", "Test", "lastName", "Doctor", "email", "registration-" + code() + "@example.test",
                "phone", "+919876543210", "roleCode", "DOCTOR", "professionalDetails", details);
        created(postJson("/api/v1/staff/onboarding", admin, payload));
        String duplicateEmail = "duplicate-" + code() + "@example.test";
        payload.put("email", duplicateEmail);
        postJson("/api/v1/staff/onboarding", admin, payload).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("select count(*) from users where email = ?", Integer.class, duplicateEmail)).isZero();
        details.put("medicalCouncil", "Another council");
        created(postJson("/api/v1/staff/onboarding", admin, payload));
        details.put("registrationNumber", "!"); payload.put("email", "invalid-" + code() + "@example.test");
        postJson("/api/v1/staff/onboarding", admin, payload).andExpect(status().isBadRequest());
        details.put("registrationNumber", "");
        postJson("/api/v1/staff/onboarding", admin, payload).andExpect(status().isBadRequest());
    }

    @Test void invitationCannotRestoreRemovedBranchAssignmentAndExpiredInvitationCanBeReissued() throws Exception {
        Env env = onboardHospital(1);
        String admin = provisionAdministrator(env, env.branchA());
        UUID staff = onboardStaff(admin, env, env.branchA(), "RECEPTIONIST");
        String email = staffEmail(staff);
        String oldToken = staffInviteToken(email);
        String id = jdbc.queryForObject("select id from staff_invitations where user_id = ?", UUID.class, staff).toString();
        jdbc.update("update staff_invitations set expires_at = now() - interval '1 day', last_sent_at = now() - interval '1 hour' where user_id = ?", staff);
        okData(postJson("/api/v1/staff/invitations/" + id + "/resend", admin, body()));
        postJsonWithHost("/api/v1/staff/invitations/accept", body("token", oldToken, "password", PASSWORD),
                tenantHostForOrganization(env.organization())).andExpect(status().isNotFound());
        String newToken = staffInviteToken(email);
        jdbc.update("update user_branches set status = 'INACTIVE' where user_id = ?", staff);
        postJsonWithHost("/api/v1/staff/invitations/accept", body("token", newToken, "password", PASSWORD),
                tenantHostForOrganization(env.organization())).andExpect(status().isBadRequest());
    }

    private Map<String, Object> professionalDetails(String role) {
        Map<String, Object> details = body("qualification", "Approved qualification", "designation", "Consultant",
                "employmentType", "FULL_TIME", "joiningDate", "2026-10-01", "experienceYears", 3);
        if (role.equals("DOCTOR") || role.equals("RADIOLOGY_STAFF")) {
            details.put("registrationNumber", "REG-" + code());
            details.put("medicalCouncil", "State Council"); details.put("registrationJurisdiction", "India");
        }
        return details;
    }

    @Test void administratorOnboardsStaffAndInvitationLifecycleIsSecure() throws Exception {
        Env env = onboardHospital(2);
        String adminToken = provisionAdministrator(env, env.branchA());

        String email = "doctor-" + UUID.randomUUID() + "@example.test";
        JsonNode onboard = created(postJson("/api/v1/staff/onboarding", adminToken,
                body("firstName", "Devi", "lastName", "Doctor", "email", email,
                        "roleCode", "DOCTOR", "branchId", env.branchA(), "employeeCode", "EMP-" + code())));
        UUID staffId = UUID.fromString(onboard.path("staffId").asText());
        assertThat(onboard.path("accountStatus").asText()).isEqualTo("PENDING_ACTIVATION");
        assertThat(onboard.path("invitationStatus").asText()).isEqualTo("SENT");
        // The onboarding response must never leak the raw token or a password.
        String onboardRaw = onboard.toString();
        assertThat(onboardRaw).doesNotContain("tokenHash", "inviteUrl", "password", "secret");

        // Employment status is ACTIVE while the login account is still pending activation.
        assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, staffId))
                .isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("SELECT account_status FROM users WHERE id = ?", String.class, staffId))
                .isEqualTo("PENDING_ACTIVATION");

        // The invitation was delivered through the notification pipeline (single-use token).
        String rawToken = staffInviteToken(email);
        assertThat(jdbc.queryForObject(
                "SELECT body FROM notifications WHERE event_type = 'STAFF_INVITATION' AND recipient = ?"
                        + " ORDER BY created_at DESC LIMIT 1", String.class, email)).contains("type=staff");
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM staff_invitations WHERE user_id = ? AND status = 'SENT'", Integer.class,
                staffId)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT length(token_hash) FROM staff_invitations WHERE user_id = ?", Integer.class, staffId))
                .isEqualTo(64);

        // The public validation endpoint previews the invitation without leaking the token.
        JsonNode preview = okData(getJson("/api/v1/staff/invitations/validate", null, "token", rawToken));
        assertThat(preview.path("valid").asBoolean()).isTrue();
        assertThat(preview.path("roleCode").asText()).isEqualTo("DOCTOR");
        assertThat(preview.path("branchId").asText()).isEqualTo(env.branchA().toString());
        assertThat(preview.toString()).doesNotContain("token");

        // The administrative view of the invitation never exposes the token digest either.
        String invitationId = onboard.path("invitationId").asText();
        JsonNode invitationView = okData(getJson("/api/v1/staff/invitations/" + invitationId, adminToken));
        assertThat(invitationView.toString()).doesNotContain("token", "secret");

        // The invited staff member accepts, sets a password and activates the login account.
        JsonNode accepted = okData(postJson("/api/v1/staff/invitations/accept", null,
                body("token", rawToken, "password", PASSWORD)));
        assertThat(accepted.path("accountStatus").asText()).isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("SELECT account_status FROM users WHERE id = ?", String.class, staffId))
                .isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM notifications n
                WHERE n.event_type = 'STAFF_INVITATION_ACCEPTED'
                  AND n.branch_id = ?
                  AND n.user_id = (SELECT created_by FROM staff_invitations WHERE id = ?)
                """, Integer.class, env.branchA(), UUID.fromString(invitationId))).isEqualTo(1);

        // Single use: the second acceptance of the same token fails.
        postJsonError("/api/v1/staff/invitations/accept", null,
                body("token", rawToken, "password", PASSWORD), 400, "INVITATION_NOT_PENDING");

        // The activated staff member can authenticate and appears in the branch-scoped directory.
        String doctorToken = login(email);
        assertThat(strings(okData(getJson("/api/v1/me", doctorToken)).path("roles"))).contains("DOCTOR");
        JsonNode directory = okData(getJson("/api/v1/staff/directory", adminToken));
        assertThat(directory.path("content")).anySatisfy(row ->
                assertThat(row.path("id").asText()).isEqualTo(staffId.toString()));

        // The 360Â° profile splits employment from account state and includes onboarding progress.
        JsonNode profile = okData(getJson("/api/v1/staff/" + staffId + "/profile", adminToken));
        assertThat(profile.path("employmentStatus").asText()).isEqualTo("ACTIVE");
        assertThat(profile.path("accountStatus").asText()).isEqualTo("ACTIVE");
        assertThat(profile.path("onboarding").path("completionPercent").asInt()).isGreaterThan(0);
    }

    @Test
    void staffEmailChangeWaitsForTenantScopedVerification() throws Exception {
        Env env = onboardHospital(2);
        String adminA = provisionAdministrator(env, env.branchA());
        UUID staffId = onboardStaff(adminA, env, env.branchA(), "RECEPTIONIST");
        String oldEmail = staffEmail(staffId);
        loginAfterAccept(oldEmail);
        String requestedEmail = "verified-" + UUID.randomUUID() + "@example.test";
        Map<String, Object> update = body("firstName", "Staff", "lastName", "Member",
                "email", requestedEmail, "phone", "+919876543210",
                "employeeCode", jdbc.queryForObject("SELECT employee_code FROM users WHERE id = ?",
                        String.class, staffId));

        JsonNode profile = okData(patchJson("/api/v1/staff/" + staffId + "/profile", adminA, update));

        assertThat(profile.path("email").asText()).isEqualTo(oldEmail);
        assertThat(profile.path("pendingEmail").asText()).isEqualTo(requestedEmail);
        assertThat(staffEmail(staffId)).isEqualTo(oldEmail);
        assertThat(jdbc.queryForObject(
                "SELECT status FROM email_change_requests WHERE user_id = ?", String.class, staffId))
                .isEqualTo("SENT");

        String notificationBody = jdbc.queryForObject(
                "SELECT body FROM notifications WHERE event_type = 'STAFF_EMAIL_CHANGE_NOTICE' AND recipient = ?"
                        + " ORDER BY created_at DESC LIMIT 1", String.class, requestedEmail);
        assertThat(notificationBody).contains("verify-email-change?token=");
        Matcher tokenMatcher = TOKEN.matcher(notificationBody);
        assertThat(tokenMatcher.find()).isTrue();
        String verificationToken = tokenMatcher.group(1);
        postJsonWithHost("/api/v1/auth/email-change/verify", body("token", verificationToken),
                tenantHostForOrganization(env.organization())).andExpect(status().isOk());

        assertThat(staffEmail(staffId)).isEqualTo(requestedEmail);
        assertThat(jdbc.queryForObject(
                "SELECT status FROM email_change_requests WHERE user_id = ?", String.class, staffId))
                .isEqualTo("COMPLETED");
        postJsonWithHost("/api/v1/auth/email-change/verify", body("token", verificationToken),
                tenantHostForOrganization(env.organization())).andExpect(status().isConflict());
    }

    @Test void expiredStaffInvitationsCannotBeAccepted() throws Exception {
        Env env = onboardHospital(1);
        String adminToken = provisionAdministrator(env, env.branchA());
        String email = "expired-" + UUID.randomUUID() + "@example.test";
        JsonNode onboard = created(postJson("/api/v1/staff/onboarding", adminToken,
                body("firstName", "Expired", "lastName", "Staff", "email", email, "roleCode", "RECEPTIONIST",
                        "branchId", env.branchA())));
        UUID invitationId = UUID.fromString(onboard.path("invitationId").asText());
        String rawToken = staffInviteToken(email);
        jdbc.update("UPDATE staff_invitations SET expires_at = now() - interval '1 hour' WHERE id = ?", invitationId);

        postJsonError("/api/v1/staff/invitations/accept", null,
                body("token", rawToken, "password", PASSWORD), 400, "INVITATION_EXPIRED");
        JsonNode preview = okData(getJson("/api/v1/staff/invitations/validate", null, "token", rawToken));
        assertThat(preview.path("valid").asBoolean()).isFalse();
        assertThat(preview.path("status").asText()).isEqualTo("EXPIRED");
    }

    // ------------------------------------------------------------------ authentication + RBAC

    @Test void unauthenticatedAndClinicalCallersCannotAccessTheStaffSurface() throws Exception {
        Env env = onboardHospital(1);
        String adminToken = provisionAdministrator(env, env.branchA());
        String doctorEmail = "clinical-" + UUID.randomUUID() + "@example.test";
        created(postJson("/api/v1/staff/onboarding", adminToken,
                body("firstName", "Clinical", "lastName", "User", "email", doctorEmail, "roleCode", "DOCTOR",
                        "branchId", env.branchA())));
        String doctorToken = loginAfterAccept(doctorEmail);

        mvc.perform(get("/api/v1/staff/directory")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/staff/directory").header(HttpHeaders.AUTHORIZATION, bearer(doctorToken))
                        .header(HttpHeaders.HOST, tenantHostForToken(doctorToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("error.code").value("ACCESS_DENIED"));
        postJsonError("/api/v1/staff/onboarding", doctorToken,
                body("firstName", "Nope", "lastName", "Nope", "email", "nope-" + UUID.randomUUID() + "@example.test",
                        "roleCode", "DOCTOR"), 403, "STAFF_ONBOARDING_FORBIDDEN");
    }

    @Test void hospitalOwnerCanReadTheBranchScopedStaffDirectory() throws Exception {
        Env env = withOwner(onboardHospital(1));
        String adminToken = provisionAdministrator(env, env.branchA());
        UUID staffId = onboardStaff(adminToken, env, env.branchA(), "RECEPTIONIST");

        JsonNode directory = okData(getJson(
                "/api/v1/staff/directory?branchId=" + env.branchA(), env.ownerToken()));

        assertThat(directory.path("content")).anySatisfy(row ->
                assertThat(row.path("id").asText()).isEqualTo(staffId.toString()));
    }

    @Test void privilegedAndCrossBranchOnboardingIsRejected() throws Exception {
        Env env = onboardHospital(2);
        String adminToken = provisionAdministrator(env, env.branchA());

        postJsonError("/api/v1/staff/onboarding", adminToken,
                body("firstName", "Escalate", "lastName", "Attempt", "email", "esc-" + UUID.randomUUID() + "@example.test",
                        "roleCode", "HOSPITAL_OWNER", "branchId", env.branchA()),
                403, "ROLE_ASSIGN_FORBIDDEN");
        postJsonError("/api/v1/staff/onboarding", adminToken,
                body("firstName", "Escalate", "lastName", "Admin", "email", "esc2-" + UUID.randomUUID() + "@example.test",
                        "roleCode", "HOSPITAL_ADMIN", "branchId", env.branchA()),
                403, "ROLE_ASSIGN_FORBIDDEN");
        postJsonError("/api/v1/staff/onboarding", adminToken,
                body("firstName", "Wrong", "lastName", "Branch", "email", "wrong-" + UUID.randomUUID() + "@example.test",
                        "roleCode", "DOCTOR", "branchId", env.branchB()),
                403, "BRANCH_ACCESS_DENIED");
        postJsonError("/api/v1/staff/onboarding", adminToken,
                body("firstName", "Unknown", "lastName", "Role", "email", "unknown-" + UUID.randomUUID() + "@example.test",
                        "roleCode", "WIZARD", "branchId", env.branchA()),
                400, "STAFF_ROLE_INVALID");
    }

    @Test void crossBranchAndCrossTenantStaffReadsAreDenied() throws Exception {
        Env owned = withOwner(onboardHospital(2));
        String adminToken = provisionAdministrator(owned, owned.branchA());
        // A branch-B administrator provisions the account within their assigned branch.
        String branchBAdmin = provisionAdministrator(owned, owned.branchB());
        UUID branchBStaff = onboardStaff(branchBAdmin, owned, owned.branchB(), "DOCTOR");

        // The branch-A administrator is denied direct read access to the branch-B account.
        mvc.perform(get("/api/v1/staff/{id}/profile", branchBStaff).header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .header(HttpHeaders.HOST, tenantHostForToken(adminToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("error.code").value("BRANCH_ACCESS_DENIED"));

        // The directory listing only ever exposes accounts within the caller's branch scope.
        JsonNode listing = okData(getJson("/api/v1/staff/directory", adminToken));
        for (JsonNode row : listing.path("content")) {
            UUID listedId = UUID.fromString(row.path("id").asText());
            List<UUID> branches = jdbc.queryForList(
                    "SELECT branch_id FROM user_branches WHERE user_id = ? AND status = 'ACTIVE'", UUID.class, listedId);
            assertThat(branches).contains(owned.branchA());
        }

        // A different tenant cannot see this hospital's staff at all.
        Env other = onboardHospital(1);
        String otherAdmin = provisionAdministrator(other, other.branchA());
        mvc.perform(get("/api/v1/staff/{id}/profile", branchBStaff)
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherAdmin))
                        .header(HttpHeaders.HOST, tenantHostForToken(otherAdmin)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("error.code").value("ORGANIZATION_ACCESS_DENIED"));
        JsonNode isolated = okData(getJson("/api/v1/staff/directory", otherAdmin));
        for (JsonNode row : isolated.path("content")) {
            assertThat(row.path("organizationId").asText()).isEqualTo(other.organization().toString());
        }
    }

    // ------------------------------------------------------------------ access control guards

    @Test void activationResendIsPostScopedAndPasswordResetRemainsForActivatedAccounts() throws Exception {
        Env env = withOwner(onboardHospital(2));
        String branchAAdmin = provisionAdministrator(env, env.branchA());
        String branchBAdmin = provisionAdministrator(env, env.branchB());
        UUID branchBStaff = onboardStaff(branchBAdmin, env, env.branchB(), "RECEPTIONIST");

        postJson("/api/v1/staff/" + branchBStaff + "/access/resend-invitation", branchAAdmin, body())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("error.code").value("BRANCH_ACCESS_DENIED"));

        Env otherTenant = onboardHospital(1);
        String otherTenantAdmin = provisionAdministrator(otherTenant, otherTenant.branchA());
        postJson("/api/v1/staff/" + branchBStaff + "/access/resend-invitation", otherTenantAdmin, body())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("error.code").value("ORGANIZATION_ACCESS_DENIED"));

        postJson("/api/v1/staff/" + UUID.randomUUID() + "/access/resend-invitation", branchBAdmin, body())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("error.code").value("USER_NOT_FOUND"));

        mvc.perform(get("/api/v1/staff/{id}/access/resend-invitation", branchBStaff)
                        .header(HttpHeaders.AUTHORIZATION, bearer(branchBAdmin))
                        .header(HttpHeaders.HOST, tenantHostForToken(branchBAdmin)))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("error.code").value("METHOD_NOT_ALLOWED"));

        jdbc.update("UPDATE staff_invitations SET status = 'REVOKED' WHERE user_id = ?", branchBStaff);
        postJson("/api/v1/staff/" + branchBStaff + "/access/resend-invitation", branchBAdmin, body())
                .andExpect(status().isOk())
                .andExpect(jsonPath("data.status").value("PENDING"));

        UUID activeStaff = onboardStaff(branchAAdmin, env, env.branchA(), "RECEPTIONIST");
        loginAfterAccept(staffEmail(activeStaff));
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM password_reset_tokens WHERE user_id = ?", Integer.class, activeStaff))
                .isZero();
        postJson("/api/v1/staff/" + activeStaff + "/access/resend-invitation", branchAAdmin, body())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("error.code").value("STAFF_ACCOUNT_ALREADY_ACTIVATED"))
                .andExpect(jsonPath("error.message").value(
                        "Only pending activation accounts can be resent. Active or credentialed accounts must use Password Reset."));
        postJson("/api/v1/staff/" + activeStaff + "/access/password-reset", branchAAdmin, body())
                .andExpect(status().isOk())
                .andExpect(jsonPath("success").value(true));
        postJson("/api/v1/staff/" + activeStaff + "/access/password-reset", branchAAdmin, body())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("error.code").value("PASSWORD_RESET_CODE_NOT_SENT"));
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM password_reset_tokens WHERE user_id = ?", Integer.class, activeStaff))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM password_reset_tokens WHERE user_id = ? AND otp_hash IS NOT NULL",
                Integer.class, activeStaff)).isEqualTo(1);
        String resetEmail = jdbc.queryForObject(
                "SELECT body FROM notifications WHERE event_type = 'HOSPITAL_PASSWORD_RESET_OTP' AND recipient = ?"
                        + " ORDER BY created_at DESC LIMIT 1", String.class, staffEmail(activeStaff));
        assertThat(resetEmail).contains(
                "http://" + tenantHostForToken(branchAAdmin) + ":5173/forgot-password?otp=1");
    }

    @Test
    void pendingInvitationResendRotatesTokenAndEnqueuesEmail() throws Exception {
        Env env = withOwner(onboardHospital(1));
        String admin = provisionAdministrator(env, env.branchA());
        UUID staffId = onboardStaff(admin, env, env.branchA(), "RECEPTIONIST");
        String email = staffEmail(staffId);
        UUID invitationId = jdbc.queryForObject(
                "SELECT id FROM staff_invitations WHERE user_id = ? ORDER BY created_at DESC LIMIT 1",
                UUID.class, staffId);
        String previousHash = jdbc.queryForObject(
                "SELECT token_hash FROM staff_invitations WHERE id = ?", String.class, invitationId);
        int notificationsBefore = jdbc.queryForObject(
                "SELECT count(*) FROM notifications WHERE event_type = 'STAFF_INVITATION' AND recipient = ?",
                Integer.class, email);

        JsonNode response = okData(postJson(
                "/api/v1/staff/" + staffId + "/access/resend-invitation", admin, body()));
        String currentHash = jdbc.queryForObject(
                "SELECT token_hash FROM staff_invitations WHERE id = ?", String.class, invitationId);

        assertThat(response.path("id").asText()).isEqualTo(invitationId.toString());
        assertThat(currentHash).isNotEqualTo(previousHash);
        assertThat(currentHash).hasSize(64);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM notifications WHERE event_type = 'STAFF_INVITATION' AND recipient = ?",
                Integer.class, email)).isEqualTo(notificationsBefore + 1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE entity_id = ? AND action = 'STAFF_INVITATION_RESENT'",
                Integer.class, invitationId)).isEqualTo(1);
    }

    @Test
    void expiredInvitationIsReissuedAsFreshPendingRowAndEnqueuesEmail() throws Exception {
        Env env = withOwner(onboardHospital(1));
        String admin = provisionAdministrator(env, env.branchA());
        UUID staffId = onboardStaff(admin, env, env.branchA(), "RECEPTIONIST");
        String email = staffEmail(staffId);
        UUID previousId = jdbc.queryForObject(
                "SELECT id FROM staff_invitations WHERE user_id = ? ORDER BY created_at DESC LIMIT 1",
                UUID.class, staffId);
        jdbc.update("UPDATE staff_invitations SET status = 'EXPIRED', expires_at = now() - interval '1 minute' WHERE id = ?",
                previousId);
        int notificationsBefore = jdbc.queryForObject(
                "SELECT count(*) FROM notifications WHERE event_type = 'STAFF_INVITATION' AND recipient = ?",
                Integer.class, email);

        JsonNode response = okData(postJson(
                "/api/v1/staff/" + staffId + "/access/resend-invitation", admin, body()));
        UUID freshId = UUID.fromString(response.path("id").asText());

        assertThat(freshId).isNotEqualTo(previousId);
        assertThat(response.path("status").asText()).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject(
                "SELECT status FROM staff_invitations WHERE id = ?", String.class, freshId))
                .isEqualTo("PENDING");
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM notifications WHERE event_type = 'STAFF_INVITATION' AND recipient = ?",
                Integer.class, email)).isEqualTo(notificationsBefore + 1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE entity_id = ? AND action = 'STAFF_INVITATION_REISSUED'",
                Integer.class, freshId)).isEqualTo(1);
    }

    @Test
    void pendingStaffWithoutInvitationRowReceivesFreshInvitation() throws Exception {
        Env env = withOwner(onboardHospital(1));
        String admin = provisionAdministrator(env, env.branchA());
        UUID staffId = onboardStaff(admin, env, env.branchA(), "RECEPTIONIST");
        String email = staffEmail(staffId);
        jdbc.update("DELETE FROM staff_invitations WHERE user_id = ?", staffId);
        int notificationsBefore = jdbc.queryForObject(
                "SELECT count(*) FROM notifications WHERE event_type = 'STAFF_INVITATION' AND recipient = ?",
                Integer.class, email);

        JsonNode response = okData(postJson(
                "/api/v1/staff/" + staffId + "/access/resend-invitation", admin, body()));
        UUID freshId = UUID.fromString(response.path("id").asText());

        assertThat(response.path("status").asText()).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM staff_invitations WHERE user_id = ?", Integer.class, staffId)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT branch_id FROM staff_invitations WHERE id = ?", UUID.class, freshId)).isEqualTo(env.branchA());
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM notifications WHERE event_type = 'STAFF_INVITATION' AND recipient = ?",
                Integer.class, email)).isEqualTo(notificationsBefore + 1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE entity_id = ? AND action = 'STAFF_INVITATION_REISSUED'",
                Integer.class, freshId)).isEqualTo(1);
    }

    @Test void loginAccessControlsEnforcePermissionsAndPrivilegedTargetGuards() throws Exception {
        Env owned = withOwner(onboardHospital(1));
        Rig rig = fullRig(owned);
        UUID staffId = onboardStaff(rig.adminToken(), owned, owned.branchA(), "RECEPTIONIST");
        String staffToken = loginAfterAccept(staffEmail(staffId));

        patchJsonError("/api/v1/staff/" + staffId + "/access/status", rig.adminToken(),
                body("status", "SUSPENDED"), 400, "SUSPENSION_REMARK_REQUIRED");
        Env otherTenant = onboardHospital(1);
        String otherTenantAdmin = provisionAdministrator(otherTenant, otherTenant.branchA());
        mvc.perform(patch("/api/v1/staff/{id}/access/status", staffId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherTenantAdmin))
                        .header(HttpHeaders.HOST, tenantHostForToken(otherTenantAdmin))
                        .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body("status", "SUSPENDED"))))
                .andExpect(status().isForbidden());

        // Suspend the login account; the sessions are revoked and login is refused.
        JsonNode suspended = okData(patchJson("/api/v1/staff/" + staffId + "/access/status", rig.adminToken(),
                body("status", "SUSPENDED", "reason", "policy")));
        assertThat(suspended.path("accountStatus").asText()).isEqualTo("SUSPENDED");
        loginExpectUnauthorized(staffEmail(staffId));
        // A suspended account can be reactivated because its credential exists.
        JsonNode reactivated = okData(patchJson("/api/v1/staff/" + staffId + "/access/status", rig.adminToken(),
                body("status", "ACTIVE")));
        assertThat(reactivated.path("accountStatus").asText()).isEqualTo("ACTIVE");
        assertThat(staffToken).isNotBlank();

        JsonNode profileBeforeEmploymentChange = okData(getJson("/api/v1/staff/" + staffId + "/profile", rig.adminToken()));
        JsonNode employmentInactive = okData(patchJson("/api/v1/staff/" + staffId + "/profile", rig.adminToken(),
                body("firstName", profileBeforeEmploymentChange.path("firstName").asText(),
                        "middleName", profileBeforeEmploymentChange.path("middleName").isNull()
                                ? null : profileBeforeEmploymentChange.path("middleName").asText(),
                        "lastName", profileBeforeEmploymentChange.path("lastName").asText(),
                        "email", profileBeforeEmploymentChange.path("email").asText(),
                        "phone", profileBeforeEmploymentChange.path("phone").asText(),
                        "employmentStatus", "INACTIVE", "reason", "Leave of absence")));
        assertThat(employmentInactive.path("employmentStatus").asText()).isEqualTo("INACTIVE");
        assertThat(employmentInactive.path("accountStatus").asText()).isEqualTo("DISABLED");
        loginExpectUnauthorized(staffEmail(staffId));

        JsonNode employmentActive = okData(patchJson("/api/v1/staff/" + staffId + "/profile", rig.adminToken(),
                body("firstName", profileBeforeEmploymentChange.path("firstName").asText(),
                        "lastName", profileBeforeEmploymentChange.path("lastName").asText(),
                        "email", profileBeforeEmploymentChange.path("email").asText(),
                        "phone", profileBeforeEmploymentChange.path("phone").asText(),
                        "employmentStatus", "ACTIVE", "reason", "Returned to work")));
        assertThat(employmentActive.path("employmentStatus").asText()).isEqualTo("ACTIVE");
        assertThat(employmentActive.path("accountStatus").asText()).isEqualTo("ACTIVE");

        okData(postJson("/api/v1/staff/" + staffId + "/remove", rig.adminToken(),
                body("reason", "Staff member left the hospital")));
        assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, staffId)).isEqualTo("INACTIVE");
        assertThat(jdbc.queryForObject("SELECT account_status FROM users WHERE id = ?", String.class, staffId)).isEqualTo("DISABLED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE id = ?", Integer.class, staffId)).isEqualTo(1);

        // A clinical caller lacks USER_DISABLE and cannot suspend anyone.
        String doctorEmail = "doctor-" + UUID.randomUUID() + "@example.test";
        created(postJson("/api/v1/staff/onboarding", rig.adminToken(),
                body("firstName", "Doc", "lastName", "Tor", "email", doctorEmail, "roleCode", "DOCTOR",
                        "branchId", owned.branchA())));
        String doctorToken = loginAfterAccept(doctorEmail);
        patchJsonError("/api/v1/staff/" + staffId + "/access/status", doctorToken,
                body("status", "DISABLED"), 403, "ACCESS_DENIED");
        patchJsonError("/api/v1/staff/" + staffId + "/access/status", doctorToken,
                body("status", "SUSPENDED"), 403, "ACCESS_DENIED");

        // An administrator cannot manage the privileged Hospital Owner account.
        patchJsonError("/api/v1/staff/" + rig.ownerUserId() + "/access/status", rig.adminToken(),
                body("status", "SUSPENDED", "reason", "security boundary test"), 403, "TARGET_PRIVILEGED_ROLE_FORBIDDEN");
        patchJsonError("/api/v1/staff/" + rig.ownerUserId() + "/access/status", rig.adminToken(),
                body("status", "SUSPENDED"), 403, "TARGET_PRIVILEGED_ROLE_FORBIDDEN");

        // A branch may have only one pending or active Hospital Admin invitation.
        String duplicateAdminEmail = "admin-duplicate-" + UUID.randomUUID() + "@example.test";
        postJson("/api/v1/invitations", owned.ownerToken(),
                body("organizationId", owned.organization(), "email", duplicateAdminEmail,
                        "roleCode", "HOSPITAL_ADMIN", "branchId", owned.branchA()))
                .andExpect(status().isConflict());

        // Self-management is forbidden (owner passes the privileged-target guard but not self).
        patchJsonError("/api/v1/staff/" + rig.ownerUserId() + "/access/status", rig.ownerToken(),
                body("status", "SUSPENDED"), 403, "SELF_MANAGEMENT_FORBIDDEN");
    }

    // ------------------------------------------------------------------ role change

    @Test void roleChangeRejectsPrivilegedRolesAndAppliesApprovedStaffRoles() throws Exception {
        Env env = onboardHospital(1);
        String adminToken = provisionAdministrator(env, env.branchA());
        UUID staffId = onboardStaff(adminToken, env, env.branchA(), "DOCTOR");
        String rawToken = staffInviteToken(staffEmail(staffId));
        okData(postJson("/api/v1/staff/invitations/accept", null, body("token", rawToken, "password", PASSWORD)));

        // Privileged role escalation through the staff surface is rejected.
        patchJsonError("/api/v1/staff/" + staffId + "/role", adminToken,
                body("roleCode", "HOSPITAL_ADMIN"), 403, "ROLE_ASSIGN_FORBIDDEN");
        patchJsonError("/api/v1/staff/" + staffId + "/role", adminToken,
                body("roleCode", "SUPER_ADMIN"), 403, "ROLE_ASSIGN_FORBIDDEN");
        for (String legacyRole : List.of("NURSE", "LAB_TECHNICIAN", "RADIOLOGIST", "ACCOUNTANT")) {
            patchJsonError("/api/v1/staff/" + staffId + "/role", adminToken,
                    body("roleCode", legacyRole), 400, "STAFF_ROLE_INVALID");
        }

        // A move within the approved staff role set is applied and audited.
        okData(patchJson("/api/v1/staff/" + staffId + "/role", adminToken, body("roleCode", "RECEPTIONIST")));
        assertThat(jdbc.queryForList(
                "SELECT r.code FROM user_roles ur JOIN roles r ON r.id = ur.role_id "
                        + "WHERE ur.user_id = ? AND ur.status = 'ACTIVE'", String.class, staffId))
                .containsExactly("RECEPTIONIST");

        // The new role takes effect on the next authentication.
        String token = login(staffEmail(staffId));
        assertThat(strings(okData(getJson("/api/v1/me", token)).path("roles"))).contains("RECEPTIONIST");
    }

    // ------------------------------------------------------------------ shift scheduling

    @Test void shiftSchedulingIsBranchScopedAndOverlapChecked() throws Exception {
        Env env = onboardHospital(2);
        String adminToken = provisionAdministrator(env, env.branchA());
        UUID staffId = onboardStaff(adminToken, env, env.branchA(), "RECEPTIONIST");

        JsonNode definition = created(postJson("/api/v1/staff/shifts/definitions?branchId=" + env.branchA(), adminToken,
                body("code", "MORNING", "name", "Morning", "startTime", "08:00", "endTime", "16:00")));
        String definitionId = definition.path("id").asText();
        String shiftDate = LocalDate.now().plusDays(1).toString();

        JsonNode shift = created(postJson("/api/v1/staff/shifts/assignments?branchId=" + env.branchA(), adminToken,
                body("userId", staffId, "shiftDefinitionId", definitionId, "shiftDate", shiftDate)));
        assertThat(shift.path("shiftCode").asText()).isEqualTo("MORNING");

        // Overlapping assignment for the same staff member is rejected.
        postJsonError("/api/v1/staff/shifts/assignments?branchId=" + env.branchA(), adminToken,
                body("userId", staffId, "shiftDefinitionId", definitionId, "shiftDate", shiftDate),
                409, "SHIFT_OVERLAP");

        // Assigning into another branch is denied for a branch-scoped administrator.
        postJsonError("/api/v1/staff/shifts/assignments?branchId=" + env.branchB(), adminToken,
                body("userId", staffId, "shiftDefinitionId", definitionId, "shiftDate", shiftDate),
                403, "BRANCH_ACCESS_DENIED");
    }

    // ------------------------------------------------------------------ documents + checklist

    @Test void staffDocumentsAndChecklistAreManagedWithinScope() throws Exception {
        Env env = onboardHospital(1);
        String adminToken = provisionAdministrator(env, env.branchA());
        UUID staffId = onboardStaff(adminToken, env, env.branchA(), "LABORATORY_STAFF");

        String content = Base64.getEncoder().encodeToString("%PDF-1.4 certificate".getBytes(StandardCharsets.UTF_8));
        JsonNode upload = created(postJson("/api/v1/staff/documents", adminToken,
                body("staffId", staffId, "category", "QUALIFICATION", "title", "Degree",
                        "fileName", "degree.pdf", "mimeType", "application/pdf", "contentBase64", content)));
        String metadataId = upload.path("metadataId").asText();
        assertThat(upload.path("verificationStatus").asText()).isEqualTo("UNVERIFIED");
        assertThat(upload.toString()).doesNotContain("storageKey", "storage_key");

        JsonNode verified = okData(patchJson("/api/v1/staff/documents/" + metadataId + "/verify", adminToken,
                body("verificationStatus", "VERIFIED")));
        assertThat(verified.path("verificationStatus").asText()).isEqualTo("VERIFIED");

        JsonNode documents = okData(getJson("/api/v1/staff/documents", adminToken, "staffId", staffId.toString()));
        assertThat(documents).hasSize(1);

        // The checklist exposes derived checkpoints and the manual orientation task only.
        JsonNode checklist = okData(getJson("/api/v1/staff/" + staffId + "/checklist", adminToken));
        assertThat(checklist.path("checkpoints")).anySatisfy(cp ->
                assertThat(cp.path("key").asText()).isEqualTo("DOCUMENTS_VERIFIED"));
        JsonNode updated = okData(patchJson("/api/v1/staff/" + staffId + "/checklist", adminToken,
                body("task", "ORIENTATION", "completed", true)));
        assertThat(updated.path("checkpoints")).anySatisfy(cp -> {
            if ("ORIENTATION_COMPLETED".equals(cp.path("key").asText())) {
                assertThat(cp.path("completed").asBoolean()).isTrue();
            }
        });
    }

    // ------------------------------------------------------------------ dashboard + audit

    @Test void dashboardAndAuditHistoryRequireDedicatedPermissions() throws Exception {
        Env env = onboardHospital(1);
        String adminToken = provisionAdministrator(env, env.branchA());
        UUID staffId = onboardStaff(adminToken, env, env.branchA(), "LABORATORY_STAFF");
        assertThat(staffId).isNotNull();

        JsonNode dashboard = okData(getJson("/api/v1/staff/dashboard", adminToken));
        assertThat(dashboard.path("organizationId").asText()).isEqualTo(env.organization().toString());
        assertThat(dashboard.path("totalStaff").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(dashboard.path("branchIds")).anySatisfy(node ->
                assertThat(node.asText()).isEqualTo(env.branchA().toString()));

        JsonNode audit = okData(getJson("/api/v1/staff/audit", adminToken));
        assertThat(audit.path("content").isArray()).isTrue();

        // A clinical account holds neither dashboard nor staff-audit permission.
        String doctorEmail = "doc-" + UUID.randomUUID() + "@example.test";
        created(postJson("/api/v1/staff/onboarding", adminToken,
                body("firstName", "Plain", "lastName", "Doctor", "email", doctorEmail, "roleCode", "DOCTOR",
                        "branchId", env.branchA())));
        String doctorToken = loginAfterAccept(doctorEmail);
        mvc.perform(get("/api/v1/staff/dashboard").header(HttpHeaders.AUTHORIZATION, bearer(doctorToken))
                        .header(HttpHeaders.HOST, tenantHostForToken(doctorToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("error.code").value("ACCESS_DENIED"));
        mvc.perform(get("/api/v1/staff/audit").header(HttpHeaders.AUTHORIZATION, bearer(doctorToken))
                        .header(HttpHeaders.HOST, tenantHostForToken(doctorToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("error.code").value("ACCESS_DENIED"));
    }

    // ------------------------------------------------------------------------------------ helpers

    private record Env(UUID planId, UUID organization, UUID branchA, UUID branchB,
                       UUID superAdmin, String platformEmail, String platformToken, String ownerEmail,
                       String ownerToken, UUID ownerUserId) { }

    private record Rig(String ownerToken, UUID ownerUserId, String adminToken) { }

    private Env onboardHospital(int branchCount) throws Exception {
        UUID superAdmin = UUID.randomUUID();
        UUID planId = UUID.randomUUID();
        String platformEmail = "platform-" + superAdmin + "@example.test";
        // Platform operator: organization_id stays NULL (V27) so no dummy hospital tenant is invented.
        jdbc.update("INSERT INTO users (id,organization_id,first_name,last_name,email,status,account_status,created_at,updated_at)"
                        + " VALUES (?, NULL, 'Platform', 'Admin', ?, 'ACTIVE', 'ACTIVE', now(), now())",
                superAdmin, platformEmail);
        jdbc.update("INSERT INTO user_credentials (id,user_id,password_hash,failed_attempts,password_changed_at,"
                        + " must_change_password,created_at,updated_at) VALUES (?, ?, ?, 0, now(), false, now(), now())",
                UUID.randomUUID(), superAdmin, encoder.encode(PASSWORD));
        jdbc.update("INSERT INTO user_roles (id,user_id,role_id,organization_id,branch_id,status,assigned_at,assigned_by)"
                        + " VALUES (?, ?, ?, NULL, NULL, 'ACTIVE', now(), ?)",
                UUID.randomUUID(), superAdmin, platformSuperAdminRole(), superAdmin);

        String platformToken = login(platformEmail);
        String hospitalName = "City General Hospital " + code();
        UUID organization = UUID.fromString(created(postJson("/api/v1/organizations", platformToken,
                body("name", hospitalName, "code", code(),
                        "email", "hospital@example.test", "timezone", "UTC", "currencyCode", "INR", "status", "ACTIVE")))
                .path("id").asText());

        jdbc.update("INSERT INTO plans (id,name,code,billing_cycle,price,currency_code,trial_days,status,"
                        + " created_at,updated_at) VALUES (?, 'Standard', ?, 'MONTHLY', 100.0000, 'INR', 0, 'ACTIVE',"
                        + " now(), now())", planId, "STD-" + code());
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
        return new Env(planId, organization, branchA, branchB, superAdmin,
                platformEmail, platformToken, ownerEmail, null, null);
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

    private UUID createBranch(String token, UUID organization, String name) throws Exception {
        return UUID.fromString(created(postJson("/api/v1/branches", token,
                body("organizationId", organization, "name", name, "code", code(),
                        "timezone", "UTC", "status", "ACTIVE"))).path("id").asText());
    }

    /** Accepts the owner invitation once and caches the owner token/id on the environment. */
    private Env withOwner(Env env) throws Exception {
        if (env.ownerToken() != null) {
            return env;
        }
        JsonNode invite = created(postJson("/api/v1/invitations", env.platformToken(),
                body("organizationId", env.organization(), "email", env.ownerEmail())));
        UUID ownerUserId = acceptOwner(invite, env.ownerEmail());
        String ownerToken = login(env.ownerEmail());
        return new Env(env.planId(), env.organization(), env.branchA(), env.branchB(),
                env.superAdmin(), env.platformEmail(), env.platformToken(), env.ownerEmail(),
                ownerToken, ownerUserId);
    }

    private String provisionAdministrator(Env env, UUID branch) throws Exception {
        Env owned = withOwner(env);
        String adminEmail = "admin-" + UUID.randomUUID() + "@example.test";
        JsonNode invite = created(postJson("/api/v1/invitations", owned.ownerToken(),
                body("organizationId", owned.organization(), "email", adminEmail,
                        "roleCode", "HOSPITAL_ADMIN", "branchId", branch)));
        acceptOwner(invite, adminEmail);
        return login(adminEmail);
    }

    private Rig fullRig(Env env) throws Exception {
        Env owned = withOwner(env);
        String adminToken = provisionAdministrator(owned, owned.branchA());
        return new Rig(owned.ownerToken(), owned.ownerUserId(), adminToken);
    }

    private UUID onboardStaff(String token, Env env, UUID branch, String roleCode) throws Exception {
        String email = "staff-" + UUID.randomUUID() + "@example.test";
        JsonNode onboard = created(postJson("/api/v1/staff/onboarding", token,
                body("firstName", "Staff", "lastName", "Member", "email", email, "roleCode", roleCode,
                        "branchId", branch)));
        return UUID.fromString(onboard.path("staffId").asText());
    }

    private String staffInviteToken(String email) {
        String bodyText = jdbc.queryForObject(
                "SELECT body FROM notifications WHERE event_type = 'STAFF_INVITATION' AND recipient = ?"
                        + " ORDER BY created_at DESC LIMIT 1", String.class, email);
        Matcher matcher = TOKEN.matcher(bodyText == null ? "" : bodyText);
        if (!matcher.find()) {
            throw new IllegalStateException("No staff invitation token found for " + email);
        }
        return matcher.group(1);
    }

    private String loginAfterAccept(String email) throws Exception {
        String rawToken = staffInviteToken(email);
        okData(postJson("/api/v1/staff/invitations/accept", null, body("token", rawToken, "password", PASSWORD)));
        return login(email);
    }

    private String staffEmail(UUID staffId) {
        return jdbc.queryForObject("SELECT email FROM users WHERE id = ?", String.class, staffId);
    }

    private UUID acceptOwner(JsonNode invitation, String email) throws Exception {
        UUID organizationId = UUID.fromString(invitation.path("organizationId").asText());
        String slug = jdbc.queryForObject("SELECT slug FROM organizations WHERE id = ?", String.class, organizationId);
        jdbc.update("INSERT INTO hospital_urls (id, organization_id, url_slug, full_url, status, reserved_at, activated_at, created_at, updated_at) "
                        + "VALUES (?, ?, ?, ?, 'ACTIVE', now(), now(), now(), now()) ON CONFLICT (organization_id) DO UPDATE SET status = 'ACTIVE', updated_at = now()",
                UUID.randomUUID(), organizationId, slug, "http://" + slug + ".vishukankal.com");
        JsonNode accepted = okData(mvc.perform(ownerAcceptRequest(tokenFrom(invitation), email, slug)));
        return UUID.fromString(accepted.path("userId").asText());
    }

    private MockHttpServletRequestBuilder ownerAcceptRequest(String token, String email, String tenantSlug) throws Exception {
        return post("/api/v1/invitations/accept").contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.HOST, tenantSlug + ".localhost")
                .content(mapper.writeValueAsString(body("token", token, "email", email,
                        "firstName", "Invited", "lastName", "Recipient", "password", PASSWORD)));
    }

    private String login(String email) throws Exception {
        UUID organizationId = jdbc.queryForObject("SELECT organization_id FROM users WHERE upper(email) = upper(?)",
                (rs, rowNum) -> rs.getObject(1, UUID.class), email);
        String host = organizationId == null ? "localhost" : jdbc.queryForObject(
                "SELECT slug || '.localhost' FROM organizations WHERE id = ?", String.class, organizationId);
        var request = post("/api/v1/auth/login").header(HttpHeaders.HOST, host)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body("email", email, "password", PASSWORD)));
        return okData(mvc.perform(request)).path("accessToken").asText();
    }

    private void loginExpectUnauthorized(String email) throws Exception {
        UUID organizationId = jdbc.queryForObject("SELECT organization_id FROM users WHERE upper(email) = upper(?)",
                (rs, rowNum) -> rs.getObject(1, UUID.class), email);
        String host = organizationId == null ? "localhost" : tenantHostForOrganization(organizationId);
        mvc.perform(post("/api/v1/auth/login").header(HttpHeaders.HOST, host)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(body("email", email, "password", PASSWORD))))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions postJson(String url, String token, Map<String, Object> payload) throws Exception {
        var request = post(url).contentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, bearer(token));
            request.header(HttpHeaders.HOST, tenantHostForToken(token));
        } else if (url.equals("/api/v1/staff/invitations/accept") && payload != null) {
            request.header(HttpHeaders.HOST, tenantHostForStaffInvitation(String.valueOf(payload.get("token"))));
        }
        if (payload != null) {
            request.content(mapper.writeValueAsString(payload));
        }
        return mvc.perform(request);
    }

    private ResultActions postJsonWithHost(String url, Map<String, Object> payload, String host) throws Exception {
        var request = post(url).contentType(MediaType.APPLICATION_JSON).header(HttpHeaders.HOST, host)
                .content(mapper.writeValueAsString(payload));
        return mvc.perform(request);
    }

    private String tenantHostForOrganization(UUID organizationId) {
        return jdbc.queryForObject("SELECT slug || '.localhost' FROM organizations WHERE id = ?",
                String.class, organizationId);
    }

    private String tenantHostForStaffInvitation(String rawToken) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(rawToken.getBytes(StandardCharsets.UTF_8));
        String tokenHash = HexFormat.of().formatHex(digest);
        return jdbc.queryForObject("SELECT o.slug || '.localhost' FROM staff_invitations i "
                        + "JOIN organizations o ON o.id = i.organization_id WHERE i.token_hash = ?",
                String.class, tokenHash);
    }

    private String tenantHostForToken(String token) throws Exception {
        String[] parts = token.split("\\.");
        if (parts.length < 2) return "localhost";
        JsonNode claims = mapper.readTree(new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8));
        String organizationId = claims.path("organizationId").asText("");
        if (organizationId.isBlank()) return "localhost";
        return jdbc.queryForObject("SELECT slug || '.localhost' FROM organizations WHERE id = ?",
                String.class, UUID.fromString(organizationId));
    }

    private ResultActions patchJson(String url, String token, Map<String, Object> payload) throws Exception {
        var request = patch(url).contentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, bearer(token));
            request.header(HttpHeaders.HOST, tenantHostForToken(token));
        }
        if (payload != null) {
            request.content(mapper.writeValueAsString(payload));
        }
        return mvc.perform(request);
    }

    private void postJsonError(String url, String token, Map<String, Object> payload,
                               int status, String code) throws Exception {
        postJson(url, token, payload)
                .andExpect(status().is(status))
                .andExpect(jsonPath("error.code").value(code));
    }

    private void patchJsonError(String url, String token,
                                Map<String, Object> payload, int status, String code) throws Exception {
        patchJson(url, token, payload)
                .andExpect(status().is(status))
                .andExpect(jsonPath("error.code").value(code));
    }

    private ResultActions getJson(String url, String token, String... params) throws Exception {
        var request = get(url).accept(MediaType.APPLICATION_JSON);
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, bearer(token));
            request.header(HttpHeaders.HOST, tenantHostForToken(token));
        } else if (url.equals("/api/v1/staff/invitations/validate")) {
            for (int index = 0; index + 1 < params.length; index += 2) {
                if ("token".equals(params[index])) {
                    request.header(HttpHeaders.HOST, tenantHostForStaffInvitation(params[index + 1]));
                    break;
                }
            }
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

    private static String code() { return UUID.randomUUID().toString().substring(0, 8).toUpperCase(); }

    private static String tokenFrom(JsonNode invitation) {
        Matcher matcher = TOKEN.matcher(invitation.path("inviteUrl").asText(""));
        if (!matcher.find()) {
            throw new IllegalStateException("Invitation URL did not contain a token");
        }
        return matcher.group(1);
    }

    private static List<String> strings(JsonNode array) {
        List<String> values = new ArrayList<>();
        array.forEach(node -> values.add(node.asText()));
        return values;
    }
}


