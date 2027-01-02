package com.hms.security.rbac;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.hms.security.rbac.entity.Permission;
import com.hms.security.rbac.entity.Role;
import com.hms.security.rbac.entity.RolePermission;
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
                                                "OPD_VIEW",
                                                "PATIENT_REFUND_VIEW",
                                                "PATIENT_REFUND_EXECUTE")
                                .doesNotContain(
                                                "PATIENT_REFUND_REQUEST",
                                                "PATIENT_REFUND_APPROVE",
                                                "PATIENT_REFUND_PROCESS",
                                                "PATIENT_REFUND_NON_CONSULTATION_VIEW",
                                                "PATIENT_REFUND_NON_CONSULTATION_REQUEST",
                                                "PATIENT_REFUND_NON_CONSULTATION_APPROVE",
                                                "PATIENT_REFUND_NON_CONSULTATION_PROCESS");
                assertThat(TenantRoleProvisioner.permissionCodesFor("RECEPTIONIST"))
                                .doesNotContain("RADIOLOGY_ORDER_CREATE");
                assertThat(TenantRoleProvisioner.permissionCodesFor("RADIOLOGY_STAFF"))
                                .contains("PACS_STUDY_CREATE", "RADIOLOGY_REPORT_FINALIZE");
                assertThat(TenantRoleProvisioner.permissionCodesFor("HOSPITAL_OWNER"))
                                .contains("PATIENT_REFUND_VIEW")
                                .doesNotContain(
                                                "PATIENT_REFUND_REQUEST",
                                                "PATIENT_REFUND_APPROVE",
                                                "PATIENT_REFUND_PROCESS",
                                                "PATIENT_REFUND_EXECUTE");
                assertThat(TenantRoleProvisioner.permissionCodesFor("HOSPITAL_ADMIN"))
                                .doesNotContain(
                                                "PATIENT_REFUND_VIEW",
                                                "PATIENT_REFUND_REQUEST",
                                                "PATIENT_REFUND_APPROVE",
                                                "PATIENT_REFUND_PROCESS",
                                                "PATIENT_REFUND_EXECUTE");
                assertThat(TenantRoleProvisioner.permissionCodesFor("DOCTOR"))
                                .contains(
                                                "OPD_VIEW", "APPOINTMENT_VIEW",
                                                "CONSULTATION_CREATE", "CONSULTATION_COMPLETE",
                                                "DOCTOR_CLINICAL_RECORD_VIEW", "LAB_RESULT_VIEW")
                                .doesNotContain(
                                                "PATIENT_REFUND_VIEW",
                                                "PATIENT_REFUND_REQUEST",
                                                "PATIENT_REFUND_APPROVE",
                                                "PATIENT_REFUND_PROCESS",
                                                "PATIENT_REFUND_EXECUTE");
                assertThat(TenantRoleProvisioner.permissionCodesFor("HOSPITAL_OWNER"))
                                .doesNotContain("CONSULTATION_CREATE");
                assertThat(TenantRoleProvisioner.permissionCodesFor("RECEPTIONIST"))
                                .doesNotContain("CONSULTATION_CREATE");
                assertThat(TenantRoleProvisioner.permissionCodesFor("RECEPTIONIST"))
                                .doesNotContain("DOCTOR_CLINICAL_RECORD_VIEW");
                assertThat(TenantRoleProvisioner.permissionCodesFor("RECEPTIONIST"))
                                .contains("LAB_ORDER_VIEW", "LAB_REPORT_PRINT")
                                .doesNotContain("LAB_RESULT_VIEW");
                assertThat(TenantRoleProvisioner.permissionCodesFor("LABORATORY_STAFF"))
                                .contains("PATIENT_VIEW", "LAB_ORDER_VIEW", "LAB_ORDER_CREATE", "LAB_RESULT_VIEW",
                                                "LAB_RESULT_ENTER", "LAB_RESULT_VERIFY",
                                                "LAB_RESULT_FINALIZE", "LAB_RESULT_AMEND");
        }

        @Test
        void reconcilesLaboratoryWorkflowPermissionsOnExistingRoles() {
                UUID organizationId = UUID.randomUUID();
                Role staff = new Role();
                staff.setId(UUID.randomUUID());
                staff.setOrganizationId(organizationId);
                staff.setCode("LABORATORY_STAFF");
                staff.setStatus("ACTIVE");

                RoleRepository roles = mock(RoleRepository.class);
                PermissionRepository permissions = mock(PermissionRepository.class);
                RolePermissionRepository rolePermissions = mock(RolePermissionRepository.class);
                Permission orderView = activePermission("LAB_ORDER_VIEW");
                Permission orderCreate = activePermission("LAB_ORDER_CREATE");
                when(roles.findFirstByOrganizationIdAndCode(organizationId, "LABORATORY_STAFF"))
                                .thenReturn(Optional.of(staff));
                when(permissions.findByCodeIn(any())).thenReturn(List.of(orderView, orderCreate));

                TenantRoleProvisioner provisioner = new TenantRoleProvisioner(
                                roles, permissions, rolePermissions, mock(UserRoleRepository.class),
                                mock(UserBranchRepository.class));

                provisioner.ensureRole(organizationId, "LABORATORY_STAFF");

                verify(permissions).findByCodeIn(Set.of(
                                "PATIENT_VIEW", "LAB_ORDER_VIEW", "LAB_ORDER_CREATE", "LAB_RESULT_VIEW",
                                "LAB_RESULT_ENTER", "LAB_RESULT_VERIFY", "LAB_RESULT_FINALIZE", "LAB_RESULT_AMEND"));
                verify(rolePermissions).findByRoleId(staff.getId());
                ArgumentCaptor<Iterable<RolePermission>> links = ArgumentCaptor.captor();
                verify(rolePermissions).saveAll(links.capture());
                List<UUID> permissionIds = new ArrayList<>();
                links.getValue().forEach(link -> permissionIds.add(link.getPermissionId()));
                assertThat(permissionIds)
                                .contains(orderView.getId(), orderCreate.getId());
        }

        @Test
        void reconcilesLabOrderReadPermissionOnExistingReceptionistRole() {
                UUID organizationId = UUID.randomUUID();
                Role receptionist = new Role();
                receptionist.setId(UUID.randomUUID());
                receptionist.setOrganizationId(organizationId);
                receptionist.setCode("RECEPTIONIST");
                receptionist.setStatus("ACTIVE");

                RoleRepository roles = mock(RoleRepository.class);
                PermissionRepository permissions = mock(PermissionRepository.class);
                RolePermissionRepository rolePermissions = mock(RolePermissionRepository.class);
                Permission orderView = activePermission("LAB_ORDER_VIEW");
                Permission labReportPrint = activePermission("LAB_REPORT_PRINT");
                Permission resultView = activePermission("LAB_RESULT_VIEW");
                RolePermission resultViewLink = new RolePermission();
                resultViewLink.setRoleId(receptionist.getId());
                resultViewLink.setPermissionId(resultView.getId());
                when(roles.findFirstByOrganizationIdAndCode(organizationId, "RECEPTIONIST"))
                                .thenReturn(Optional.of(receptionist));
                when(permissions.findByCodeIn(Set.of("LAB_ORDER_VIEW", "LAB_REPORT_PRINT")))
                                .thenReturn(List.of(orderView, labReportPrint));
                when(permissions.findByCodeIn(Set.of("LAB_RESULT_VIEW"))).thenReturn(List.of(resultView));
                when(rolePermissions.findByRoleId(receptionist.getId())).thenReturn(List.of(resultViewLink));

                TenantRoleProvisioner provisioner = new TenantRoleProvisioner(
                                roles, permissions, rolePermissions, mock(UserRoleRepository.class),
                                mock(UserBranchRepository.class));

                provisioner.ensureRole(organizationId, "RECEPTIONIST");

                verify(permissions).findByCodeIn(Set.of("LAB_ORDER_VIEW", "LAB_REPORT_PRINT"));
                verify(permissions).findByCodeIn(Set.of("LAB_RESULT_VIEW"));
                verify(rolePermissions).deleteAll(List.of(resultViewLink));
                ArgumentCaptor<Iterable<RolePermission>> links = ArgumentCaptor.captor();
                verify(rolePermissions).saveAll(links.capture());
                List<UUID> permissionIds = new ArrayList<>();
                links.getValue().forEach(link -> permissionIds.add(link.getPermissionId()));
                assertThat(permissionIds)
                                .contains(orderView.getId(), labReportPrint.getId())
                                .doesNotContain(resultView.getId());
        }

        private static Permission activePermission(String code) {
                Permission permission = new Permission();
                permission.setId(UUID.randomUUID());
                permission.setCode(code);
                permission.setStatus("ACTIVE");
                return permission;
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

                Permission refundView = new Permission();
                refundView.setId(UUID.randomUUID());
                refundView.setCode("PATIENT_REFUND_VIEW");
                refundView.setStatus("ACTIVE");

                Permission refundExecute = new Permission();
                refundExecute.setId(UUID.randomUUID());
                refundExecute.setCode("PATIENT_REFUND_EXECUTE");
                refundExecute.setStatus("ACTIVE");

                Permission opdView = new Permission();
                opdView.setId(UUID.randomUUID());
                opdView.setCode("OPD_VIEW");
                opdView.setStatus("ACTIVE");

                RoleRepository roles = mock(RoleRepository.class);
                PermissionRepository permissions = mock(PermissionRepository.class);
                RolePermissionRepository rolePermissions = mock(RolePermissionRepository.class);
                when(roles.findFirstByOrganizationIdAndCode(organizationId, "RECEPTIONIST"))
                                .thenReturn(Optional.of(receptionist));
                when(permissions.findByCodeIn(any()))
                                .thenReturn(List.of(billView, billCreate, paymentCreate, refundView, refundExecute,
                                                opdView));

                TenantRoleProvisioner provisioner = new TenantRoleProvisioner(
                                roles, permissions, rolePermissions, mock(UserRoleRepository.class),
                                mock(UserBranchRepository.class));

                assertThat(provisioner.ensureRole(organizationId, "RECEPTIONIST")).isSameAs(receptionist);
                verify(permissions).findByCodeIn(Set.of(
                                "PATIENT_BILL_VIEW", "PATIENT_BILL_CREATE", "PATIENT_PAYMENT_CREATE",
                                "PATIENT_REFUND_VIEW", "PATIENT_REFUND_EXECUTE", "OPD_VIEW",
                                "IPD_DISCHARGE"));
                verify(rolePermissions, atLeastOnce()).saveAll(any());
        }

        @Test
        @SuppressWarnings("unchecked")
        void reconcilesDoctorConsultationPermissionsOnExistingDoctorRoles() {
                UUID organizationId = UUID.randomUUID();
                Role doctor = new Role();
                doctor.setId(UUID.randomUUID());
                doctor.setOrganizationId(organizationId);
                doctor.setCode("DOCTOR");
                doctor.setStatus("ACTIVE");

                Permission opdView = new Permission();
                opdView.setId(UUID.randomUUID());
                opdView.setCode("OPD_VIEW");
                opdView.setStatus("ACTIVE");

                Permission consultationCreate = new Permission();
                consultationCreate.setId(UUID.randomUUID());
                consultationCreate.setCode("CONSULTATION_CREATE");
                consultationCreate.setStatus("ACTIVE");

                Permission consultationComplete = new Permission();
                consultationComplete.setId(UUID.randomUUID());
                consultationComplete.setCode("CONSULTATION_COMPLETE");
                consultationComplete.setStatus("ACTIVE");

                Permission clinicalRecordView = new Permission();
                clinicalRecordView.setId(UUID.randomUUID());
                clinicalRecordView.setCode("DOCTOR_CLINICAL_RECORD_VIEW");
                clinicalRecordView.setStatus("ACTIVE");

                Permission labOrderCreate = new Permission();
                labOrderCreate.setId(UUID.randomUUID());
                labOrderCreate.setCode("LAB_ORDER_CREATE");
                labOrderCreate.setStatus("ACTIVE");

                Permission labResultView = new Permission();
                labResultView.setId(UUID.randomUUID());
                labResultView.setCode("LAB_RESULT_VIEW");
                labResultView.setStatus("ACTIVE");

                Permission radiologyOrderCreate = new Permission();
                radiologyOrderCreate.setId(UUID.randomUUID());
                radiologyOrderCreate.setCode("RADIOLOGY_ORDER_CREATE");
                radiologyOrderCreate.setStatus("ACTIVE");

                RoleRepository roles = mock(RoleRepository.class);
                PermissionRepository permissions = mock(PermissionRepository.class);
                RolePermissionRepository rolePermissions = mock(RolePermissionRepository.class);
                when(roles.findFirstByOrganizationIdAndCode(organizationId, "DOCTOR"))
                                .thenReturn(Optional.of(doctor));
                when(rolePermissions.findByRoleId(doctor.getId())).thenReturn(List.of());
                Set<String> expectedCodes = Set.of(
                                "OPD_VIEW", "CONSULTATION_CREATE", "CONSULTATION_COMPLETE",
                                        "LAB_ORDER_CREATE", "LAB_RESULT_VIEW", "RADIOLOGY_ORDER_CREATE",
                                "DOCTOR_CLINICAL_RECORD_VIEW");
                when(permissions.findByCodeIn(expectedCodes)).thenReturn(List.of(
                                opdView, consultationCreate, consultationComplete,
                                        labOrderCreate, labResultView, radiologyOrderCreate, clinicalRecordView));

                TenantRoleProvisioner provisioner = new TenantRoleProvisioner(
                                roles, permissions, rolePermissions, mock(UserRoleRepository.class),
                                mock(UserBranchRepository.class));

                assertThat(provisioner.ensureRole(organizationId, "DOCTOR")).isSameAs(doctor);

                verify(permissions).findByCodeIn(expectedCodes);
                ArgumentCaptor<Iterable<com.hms.security.rbac.entity.RolePermission>> links =
                                ArgumentCaptor.forClass(Iterable.class);
                verify(rolePermissions).saveAll(links.capture());
                assertThat(links.getValue()).extracting(
                                rolePermission -> rolePermission.getPermissionId())
                                .containsExactlyInAnyOrder(
                                                opdView.getId(), consultationCreate.getId(),
                                                consultationComplete.getId(), labOrderCreate.getId(),
                                                labResultView.getId(), radiologyOrderCreate.getId(),
                                                clinicalRecordView.getId());
        }
}
