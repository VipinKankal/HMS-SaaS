package com.hms.modules.ipd.service;

import com.hms.common.exception.AuthorizationException;
import com.hms.modules.ipd.entity.Admission;
import com.hms.security.AuthenticatedUser;
import com.hms.security.AuthorizationService;
import com.hms.security.rbac.service.TenantRoleProvisioner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IpdMedicalClearanceAuthorizationServiceTest {

    @Mock private AuthorizationService authorizationService;
    @Mock private JdbcTemplate jdbc;

    private final UUID userId = UUID.randomUUID();
    private final UUID organizationId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();
    private final UUID doctorProfileId = UUID.randomUUID();
    private IpdMedicalClearanceAuthorizationService service;

    @BeforeEach
    void setUp() {
        service = new IpdMedicalClearanceAuthorizationService(authorizationService, jdbc);
    }

    @Test
    void treatingDoctorCanApproveAssignedAdmission() {
        stubActiveDoctor();
        when(jdbc.queryForObject(contains("select exists"), eq(Boolean.class), any(Object[].class)))
                .thenReturn(true);

        var actor = service.requireAuthorizedDoctor(admission(organizationId, branchId));

        assertThat(actor.doctorProfileId()).isEqualTo(doctorProfileId);
        assertThat(actor.authorizationType()).isEqualTo("TREATING_DOCTOR");
        verify(authorizationService).requirePermission("IPD_MEDICAL_CLEARANCE_APPROVE");
    }

    @Test
    void authorizedCoveringDoctorCanApproveSpecificAdmission() {
        stubActiveDoctor();
        UUID coveringAuthorizationId = UUID.randomUUID();
        when(jdbc.queryForObject(contains("select exists"), eq(Boolean.class), any(Object[].class)))
                .thenReturn(false);
        when(jdbc.query(contains("from ipd_covering_doctor_authorizations"),
                org.mockito.ArgumentMatchers.<RowMapper<UUID>>any(),
                any(Object[].class))).thenReturn(List.of(coveringAuthorizationId));

        var actor = service.requireAuthorizedDoctor(admission(organizationId, branchId));

        assertThat(actor.authorizationType()).isEqualTo("COVERING_DOCTOR");
        assertThat(actor.coveringAuthorizationId()).isEqualTo(coveringAuthorizationId);
        verify(jdbc).query(contains("revoked_at is null"), org.mockito.ArgumentMatchers.<RowMapper<UUID>>any(),
                eq(organizationId), eq(branchId), any(UUID.class), eq(doctorProfileId));
    }

    @Test
    void unassignedDoctorCannotApproveAdmission() {
        stubActiveDoctor();
        when(jdbc.queryForObject(contains("select exists"), eq(Boolean.class), any(Object[].class)))
                .thenReturn(false);
        when(jdbc.query(contains("from ipd_covering_doctor_authorizations"),
                org.mockito.ArgumentMatchers.<RowMapper<UUID>>any(),
                any(Object[].class))).thenReturn(List.of());

        assertThatThrownBy(() -> service.requireAuthorizedDoctor(admission(organizationId, branchId)))
                .isInstanceOf(AuthorizationException.class)
                .satisfies(exception -> assertThat(((AuthorizationException) exception).getCode())
                        .isEqualTo("IPD_MEDICAL_CLEARANCE_ACCESS_DENIED"));
    }

    @Test
    void doctorFromAnotherOrganizationOrBranchCannotApprove() {
        stubActiveDoctor();

        assertThatThrownBy(() -> service.requireAuthorizedDoctor(admission(UUID.randomUUID(), branchId)))
                .isInstanceOf(AuthorizationException.class);
        assertThatThrownBy(() -> service.requireAuthorizedDoctor(admission(organizationId, UUID.randomUUID())))
                .isInstanceOf(AuthorizationException.class);

        verify(jdbc, never()).queryForObject(anyString(), eq(Boolean.class), any(Object[].class));
    }

    @Test
    void coveringAuthorizationCannotBeGrantedByAnotherCoveringDoctor() {
        stubActiveDoctor();
        when(jdbc.queryForObject(contains("select exists"), eq(Boolean.class), any(Object[].class)))
                .thenReturn(false);

        assertThatThrownBy(() -> service.requireTreatingDoctor(admission(organizationId, branchId)))
                .isInstanceOf(AuthorizationException.class);
    }

    @Test
    void clearancePermissionIsProvisionedOnlyForDoctors() {
        assertThat(TenantRoleProvisioner.permissionCodesFor("DOCTOR"))
                .contains("IPD_MEDICAL_CLEARANCE_APPROVE");
        for (String role : List.of(
                "RECEPTIONIST", "HOSPITAL_ADMIN", "HOSPITAL_OWNER", "SUPER_ADMIN")) {
            assertThat(TenantRoleProvisioner.permissionCodesFor(role))
                    .doesNotContain("IPD_MEDICAL_CLEARANCE_APPROVE");
        }
    }

    @Test
    void receptionistAdminOwnerAndPlatformAdminCannotApprove() {
        for (String role : List.of("RECEPTIONIST", "HOSPITAL_ADMIN", "HOSPITAL_OWNER", "SUPER_ADMIN")) {
            UUID tenant = "SUPER_ADMIN".equals(role) ? null : organizationId;
            AuthenticatedUser user = new AuthenticatedUser(
                    userId, tenant, "SUPER_ADMIN".equals(role) ? null : branchId,
                    Set.of(role, "DOCTOR"), Set.of("IPD_MEDICAL_CLEARANCE_APPROVE"), 1);
            when(authorizationService.currentUser()).thenReturn(user);

            assertThatThrownBy(service::requireActiveDoctor)
                    .as("role %s is excluded", role)
                    .isInstanceOf(AuthorizationException.class);
        }

        verify(authorizationService, never()).requirePermission("IPD_MEDICAL_CLEARANCE_APPROVE");
        verifyNoInteractions(jdbc);
    }

    private void stubActiveDoctor() {
        AuthenticatedUser user = new AuthenticatedUser(
                userId, organizationId, branchId, Set.of("DOCTOR"),
                Set.of("IPD_MEDICAL_CLEARANCE_APPROVE"), 1);
        when(authorizationService.currentUser()).thenReturn(user);
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(jdbc.query(contains("from users u"), org.mockito.ArgumentMatchers
                .<RowMapper<IpdMedicalClearanceAuthorizationService.DoctorActor>>any(),
                any(Object[].class))).thenReturn(List.of(new IpdMedicalClearanceAuthorizationService.DoctorActor(
                userId, doctorProfileId, organizationId, branchId, null, null)));
    }

    private Admission admission(UUID organization, UUID branch) {
        Admission admission = new Admission();
        admission.setId(UUID.randomUUID());
        admission.setOrganizationId(organization);
        admission.setBranchId(branch);
        return admission;
    }
}
