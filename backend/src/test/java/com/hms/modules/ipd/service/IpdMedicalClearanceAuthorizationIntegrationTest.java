package com.hms.modules.ipd.service;

import com.hms.common.exception.AuthorizationException;
import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.ipd.repository.AdmissionRepository;
import com.hms.security.AuthenticatedUser;
import com.hms.security.ProductCode;
import com.hms.testing.PostgresTestDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "logging.level.root=WARN",
        "logging.level.org.hibernate.SQL=OFF"
})
@EnabledIf("databaseAvailable")
class IpdMedicalClearanceAuthorizationIntegrationTest {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private AdmissionRepository admissions;
    @Autowired private IpdMedicalClearanceAuthorizationService authorization;

    private UUID organizationId;
    private UUID branchId;

    static boolean databaseAvailable() {
        return PostgresTestDatabase.available();
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        PostgresTestDatabase.configure(registry);
    }

    @BeforeEach
    void setUp() {
        organizationId = UUID.randomUUID();
        branchId = UUID.randomUUID();
        persistBranch(organizationId, branchId);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void treatingDoctorIsAdmissionScopedAndUnassignedDoctorIsRejected() {
        DoctorFixture treatingDoctor = createDoctor(organizationId, branchId);
        Admission assignedAdmission = createAdmission(organizationId, branchId, treatingDoctor.profileId());

        authenticate(treatingDoctor, organizationId, branchId);
        var actor = authorization.requireAuthorizedDoctor(assignedAdmission);

        assertThat(actor.authorizationType()).isEqualTo("TREATING_DOCTOR");
        Admission unassignedAdmission = createAdmission(organizationId, branchId, null);
        assertThatThrownBy(() -> authorization.requireAuthorizedDoctor(unassignedAdmission))
                .isInstanceOf(AuthorizationException.class);
    }

    @Test
    void activeCoveringAuthorizationWorksAndExpiredOrRevokedAuthorizationDoesNot() {
        DoctorFixture treatingDoctor = createDoctor(organizationId, branchId);
        DoctorFixture coveringDoctor = createDoctor(organizationId, branchId);
        DoctorFixture expiredDoctor = createDoctor(organizationId, branchId);
        DoctorFixture revokedDoctor = createDoctor(organizationId, branchId);
        Admission admission = createAdmission(organizationId, branchId, treatingDoctor.profileId());
        Instant now = Instant.now();
        UUID coveringAuthorizationId = authorizeCoveringDoctor(
                admission, treatingDoctor, coveringDoctor, now.minusSeconds(60), now.plusSeconds(3600), null);
        authorizeCoveringDoctor(
                admission, treatingDoctor, expiredDoctor, now.minusSeconds(3600), now.minusSeconds(60), null);
        authorizeCoveringDoctor(
                admission, treatingDoctor, revokedDoctor, now.minusSeconds(60), now.plusSeconds(3600), now);

        authenticate(coveringDoctor, organizationId, branchId);
        var actor = authorization.requireAuthorizedDoctor(admission);
        assertThat(actor.authorizationType()).isEqualTo("COVERING_DOCTOR");
        assertThat(actor.coveringAuthorizationId()).isEqualTo(coveringAuthorizationId);

        authenticate(expiredDoctor, organizationId, branchId);
        assertThatThrownBy(() -> authorization.requireAuthorizedDoctor(admission))
                .isInstanceOf(AuthorizationException.class);
        authenticate(revokedDoctor, organizationId, branchId);
        assertThatThrownBy(() -> authorization.requireAuthorizedDoctor(admission))
                .isInstanceOf(AuthorizationException.class);
    }

    @Test
    void anotherBranchOrOrganizationCannotAccessTheAdmission() {
        UUID anotherBranch = UUID.randomUUID();
        UUID anotherOrganization = UUID.randomUUID();
        UUID anotherOrganizationBranch = UUID.randomUUID();
        persistBranch(organizationId, anotherBranch);
        persistBranch(anotherOrganization, anotherOrganizationBranch);
        DoctorFixture anotherBranchDoctor = createDoctor(organizationId, anotherBranch);
        DoctorFixture anotherOrganizationDoctor = createDoctor(anotherOrganization, anotherOrganizationBranch);
        Admission admission = createAdmission(organizationId, branchId, anotherBranchDoctor.profileId());

        authenticate(anotherBranchDoctor, organizationId, anotherBranchDoctor.branchId());
        assertThatThrownBy(() -> authorization.requireAuthorizedDoctor(admission))
                .isInstanceOf(AuthorizationException.class);

        authenticate(anotherOrganizationDoctor,
                anotherOrganizationDoctor.organizationId(), anotherOrganizationDoctor.branchId());
        assertThatThrownBy(() -> authorization.requireAuthorizedDoctor(admission))
                .isInstanceOf(AuthorizationException.class);
    }

    private DoctorFixture createDoctor(UUID organization, UUID branch) {
        UUID userId = UUID.randomUUID();
        UUID profileId = UUID.randomUUID();
        UUID roleId = doctorRoleForOrganization(organization);
        jdbc.update("""
                insert into users
                    (id, organization_id, first_name, last_name, email, account_status, status, created_at, updated_at)
                values (?, ?, 'Clearance', 'Doctor', ?, 'ACTIVE', 'ACTIVE', now(), now())
                """, userId, organization, userId + "@clearance.invalid");
        jdbc.update("""
                insert into doctor_profiles (id, user_id, specialization, status, created_at, updated_at)
                values (?, ?, 'General Medicine', 'ACTIVE', now(), now())
                """, profileId, userId);
        jdbc.update("""
                insert into user_branches
                    (id, user_id, organization_id, branch_id, status, assigned_at, assigned_by)
                values (?, ?, ?, ?, 'ACTIVE', now(), ?)
                """, UUID.randomUUID(), userId, organization, branch, userId);
        jdbc.update("""
                insert into user_roles
                    (id, user_id, role_id, organization_id, branch_id, status, assigned_at, assigned_by)
                values (?, ?, ?, ?, ?, 'ACTIVE', now(), ?)
                """, UUID.randomUUID(), userId, roleId, organization, branch, userId);
        return new DoctorFixture(userId, profileId, organization, branch);
    }

    private UUID doctorRoleForOrganization(UUID organization) {
        List<UUID> existing = jdbc.query("""
                select id from roles where organization_id = ? and code = 'DOCTOR'
                """, (rs, row) -> rs.getObject("id", UUID.class), organization);
        if (!existing.isEmpty()) return existing.getFirst();
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into roles
                    (id, organization_id, code, name, scope_type, system_role, status, created_at, updated_at)
                values (?, ?, 'DOCTOR', 'Doctor', 'ORGANIZATION', true, 'ACTIVE', now(), now())
                """, id, organization);
        return id;
    }

    private Admission createAdmission(UUID organization, UUID branch, UUID treatingDoctorProfileId) {
        Admission admission = new Admission();
        admission.setOrganizationId(organization);
        admission.setBranchId(branch);
        admission.setAdmittingDoctorId(treatingDoctorProfileId);
        admission.setAdmittedAt(Instant.now().minusSeconds(3600));
        admission.setStatus("ADMITTED");
        admission.setCreatedAt(Instant.now());
        admission.setUpdatedAt(Instant.now());
        return admissions.saveAndFlush(admission);
    }

    private UUID authorizeCoveringDoctor(
            Admission admission, DoctorFixture treatingDoctor, DoctorFixture coveringDoctor,
            Instant validFrom, Instant validUntil, Instant revokedAt) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into ipd_covering_doctor_authorizations
                    (id, organization_id, branch_id, admission_id, doctor_profile_id,
                     authorized_by_user_id, authorized_at, valid_from, valid_until,
                     revoked_at, revoked_by_user_id, revocation_reason, created_at, updated_at)
                values (?, ?, ?, ?, ?, ?, now(), ?, ?, ?, ?, ?, now(), now())
                """, id, admission.getOrganizationId(), admission.getBranchId(), admission.getId(),
                coveringDoctor.profileId(), treatingDoctor.userId(), Timestamp.from(validFrom),
                Timestamp.from(validUntil), revokedAt == null ? null : Timestamp.from(revokedAt),
                revokedAt == null ? null : treatingDoctor.userId(),
                revokedAt == null ? null : "Revoked for integration test");
        return id;
    }

    private void authenticate(DoctorFixture doctor, UUID organization, UUID branch) {
        var principal = new AuthenticatedUser(
                doctor.userId(), organization, branch, Set.of("DOCTOR"),
                Set.of("IPD_MEDICAL_CLEARANCE_APPROVE"), 1, ProductCode.HMS);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }

    private void persistBranch(UUID organization, UUID branch) {
        jdbc.update("""
                insert into organizations
                    (id, name, code, slug, email, timezone, currency_code, status, created_at, updated_at)
                values (?, 'Clearance Test', ?, ?, ?, 'UTC', 'USD', 'ACTIVE', now(), now())
                on conflict (id) do nothing
                """, organization, organization.toString(), organization.toString().replace("-", ""),
                organization + "@clearance.invalid");
        jdbc.update("""
                insert into branches
                    (id, organization_id, name, code, timezone, status, created_at, updated_at)
                values (?, ?, 'Clearance Branch', ?, 'UTC', 'ACTIVE', now(), now())
                on conflict (id) do nothing
                """, branch, organization, branch.toString());
    }

    private record DoctorFixture(UUID userId, UUID profileId, UUID organizationId, UUID branchId) { }
}
