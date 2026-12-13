package com.hms.security.rbac;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.hms.security.rbac.entity.Permission;
import com.hms.security.rbac.entity.Role;
import com.hms.security.rbac.repository.PermissionRepository;
import com.hms.security.rbac.repository.RolePermissionRepository;
import com.hms.security.rbac.repository.RoleRepository;
import com.hms.security.rbac.repository.UserRoleRepository;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.security.rbac.service.TenantRoleProvisioner;

class TenantRoleProvisionerPolicyTest {

    @Test
    void provisionsConsultationRefundAccessOnlyToReceptionistsAndReadOnlyToOwners() {
        assertThat(TenantRoleProvisioner.permissionCodesFor("RECEPTIONIST"))
                .contains(
                        "PATIENT_BILL_VIEW",
                        "PATIENT_BILL_CREATE",
                        "PATIENT_PAYMENT_VIEW",
                        "PATIENT_PAYMENT_CREATE",
                        "PATIENT_REFUND_VIEW",
                        "PATIENT_REFUND_REQUEST",
                        "PATIENT_REFUND_APPROVE",
                        "PATIENT_REFUND_PROCESS")
                .doesNotContain(
                        "PATIENT_REFUND_NON_CONSULTATION_VIEW",
                        "PATIENT_REFUND_NON_CONSULTATION_REQUEST",
                        "PATIENT_REFUND_NON_CONSULTATION_APPROVE",
                        "PATIENT_REFUND_NON_CONSULTATION_PROCESS");
        assertThat(TenantRoleProvisioner.permissionCodesFor("HOSPITAL_OWNER"))
                .contains("PATIENT_REFUND_VIEW")
                .doesNotContain(
                        "PATIENT_REFUND_REQUEST",
                        "PATIENT_REFUND_APPROVE",
                        "PATIENT_REFUND_PROCESS");
        assertThat(TenantRoleProvisioner.permissionCodesFor("HOSPITAL_ADMIN"))
                .doesNotContain(
                        "PATIENT_REFUND_VIEW",
                        "PATIENT_REFUND_REQUEST",
                        "PATIENT_REFUND_APPROVE",
                        "PATIENT_REFUND_PROCESS");
        assertThat(TenantRoleProvisioner.permissionCodesFor("DOCTOR"))
                .doesNotContain(
                        "PATIENT_REFUND_VIEW",
                        "PATIENT_REFUND_REQUEST",
                        "PATIENT_REFUND_APPROVE",
                        "PATIENT_REFUND_PROCESS");
    }

    @Test
    void reconcilesPatientBillingPermissionsOnAnExistingReceptionistRole() {
        UUID organizationId = UUID.randomUUID();
        Role receptionist = new Role();
        receptionist.setId(UUID.randomUUID());
        receptionist.setOrganizationId(organizationId);
        receptionist.setCode("RECEPTIONIST");
        receptionist.setStatus("ACTIVE");

        Permission billView = new Permission();
        billView.setId(UUID.randomUUID());
        billView.setCode("PATIENT_BILL_VIEW");
        billView.setStatus("ACTIVE");

        Permission billCreate = new Permission();
        billCreate.setId(UUID.randomUUID());
        billCreate.setCode("PATIENT_BILL_CREATE");
        billCreate.setStatus("ACTIVE");

        Permission paymentCreate = new Permission();
        paymentCreate.setId(UUID.randomUUID());
        paymentCreate.setCode("PATIENT_PAYMENT_CREATE");
        paymentCreate.setStatus("ACTIVE");

        RoleRepository roles = mock(RoleRepository.class);
        PermissionRepository permissions = mock(PermissionRepository.class);
        RolePermissionRepository rolePermissions = mock(RolePermissionRepository.class);
        when(roles.findFirstByOrganizationIdAndCode(organizationId, "RECEPTIONIST"))
                .thenReturn(Optional.of(receptionist));
        when(permissions.findByCodeIn(any())).thenReturn(List.of(billView, billCreate, paymentCreate));

        TenantRoleProvisioner provisioner = new TenantRoleProvisioner(
                roles, permissions, rolePermissions, mock(UserRoleRepository.class),
                mock(UserBranchRepository.class));

        assertThat(provisioner.ensureRole(organizationId, "RECEPTIONIST")).isSameAs(receptionist);
        verify(permissions).findByCodeIn(Set.of(
                "PATIENT_BILL_VIEW", "PATIENT_BILL_CREATE", "PATIENT_PAYMENT_CREATE"));
        verify(rolePermissions).saveAll(any());
    }
}
