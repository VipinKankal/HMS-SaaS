package com.hms.modules.owner;

import com.hms.modules.pricing.repository.ServicePriceVersionRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.security.AuthorizationService;
import com.hms.modules.doctor.entity.DoctorProfile;
import com.hms.modules.doctor.repository.DoctorFeeRepository;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
import com.hms.modules.laboratory.entity.LabTestMaster;
import com.hms.modules.laboratory.repository.LabTestMasterRepository;
import com.hms.modules.pricing.dto.request.ServicePriceVersionCreateRequest;
import com.hms.modules.pricing.dto.response.PricingCatalogResponse;
import com.hms.modules.pricing.dto.response.ServicePriceVersionResponse;
import com.hms.modules.pricing.service.OwnerPricingImpactService;
import com.hms.modules.pricing.service.OwnerPricingService;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.pricing.entity.ServicePriceVersion;
import com.hms.modules.pricing.repository.ServicePriceVersionRepository;
import com.hms.modules.radiology.repository.RadiologyProcedureRepository;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.appointment.repository.AppointmentTypeRepository;
import com.hms.modules.staff.repository.StaffInvitationRepository;

@ExtendWith(MockitoExtension.class)
class OwnerPricingServiceTest {

    @Mock private AuthorizationService authorization;
    @Mock private AuditService auditService;
    @Mock private ServicePriceVersionRepository versionRepository;
    @Mock private LabTestMasterRepository labTestMasterRepository;
    @Mock private RadiologyProcedureRepository radiologyProcedureRepository;
    @Mock private DoctorProfileRepository doctorProfileRepository;
    @Mock private DoctorFeeRepository doctorFeeRepository;
    @Mock private UserRepository userRepository;
    @Mock private StaffInvitationRepository staffInvitationRepository;
    @Mock private BranchRepository branchRepository;
    @Mock private OrganizationRepository organizationRepository;
    @Mock private AppointmentTypeRepository appointmentTypeRepository;
    @Mock private OwnerPricingImpactService impactService;

    private OwnerPricingService service;

    private final UUID organizationId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new OwnerPricingService(
                authorization, auditService, versionRepository, labTestMasterRepository,
                radiologyProcedureRepository, doctorProfileRepository, doctorFeeRepository,
                userRepository, staffInvitationRepository, branchRepository, organizationRepository,
                appointmentTypeRepository, impactService);
    }

    private void stubOrgCurrency() {
        Organization organization = mock(Organization.class);
        when(organization.getCurrencyCode()).thenReturn("INR");
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
    }

    @Test
    void createLabVersionRequiresImmutableLaboratoryPublication() {
        stubOrgCurrency();
        UUID testId = UUID.randomUUID();
        LabTestMaster test = new LabTestMaster();
        test.setId(testId);
        test.setOrganizationId(organizationId);
        test.setName("Complete Blood Count");
        test.setCode("LAB-CBC");
        test.setPrice(new BigDecimal("150.0000"));
        when(labTestMasterRepository.findById(testId)).thenReturn(Optional.of(test));

        ServicePriceVersion active = new ServicePriceVersion();
        active.setId(UUID.randomUUID());
        active.setStatus(ServicePriceVersion.STATUS_ACTIVE);
        active.setPrice(new BigDecimal("150.0000"));
        when(versionRepository.findActive(eq(ServicePriceVersion.KIND_LAB_TEST), eq(testId),
                isNull(), isNull(), eq(ServicePriceVersion.STATUS_ACTIVE)))
                .thenReturn(Optional.of(active));
        when(versionRepository.save(any(ServicePriceVersion.class))).thenAnswer(invocation -> {
            ServicePriceVersion entity = invocation.getArgument(0);
            if (entity.getId() == null) {
                entity.setId(UUID.randomUUID());
            }
            return entity;
        });

        ServicePriceVersionCreateRequest request = new ServicePriceVersionCreateRequest(
                "LAB_TEST", testId, null, null, new BigDecimal("250.0000"),
                null, "Fee revision", null);
        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(BusinessValidationException.class)
                .hasFieldOrPropertyWithValue("code", "LAB_PRICING_PREVIEW_REQUIRED");
        assertThat(active.getStatus()).isEqualTo(ServicePriceVersion.STATUS_ACTIVE);
        assertThat(test.getPrice()).isEqualByComparingTo("150");
        verify(versionRepository, never()).save(any());
        verify(labTestMasterRepository, never()).save(any());
        verify(auditService, never()).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createFutureLaboratoryVersionRequiresImmutableLaboratoryPublication() {
        stubOrgCurrency();
        UUID testId = UUID.randomUUID();
        LabTestMaster test = new LabTestMaster();
        test.setId(testId);
        test.setOrganizationId(organizationId);
        test.setCode("LAB-LIPID");
        test.setPrice(new BigDecimal("300.0000"));
        when(labTestMasterRepository.findById(testId)).thenReturn(Optional.of(test));
        when(versionRepository.findActive(any(), eq(testId), isNull(), isNull(),
                eq(ServicePriceVersion.STATUS_ACTIVE))).thenReturn(Optional.empty());
        when(versionRepository.save(any(ServicePriceVersion.class))).thenAnswer(invocation -> {
            ServicePriceVersion entity = invocation.getArgument(0);
            if (entity.getId() == null) {
                entity.setId(UUID.randomUUID());
            }
            return entity;
        });

        Instant future = Instant.now().plus(7, ChronoUnit.DAYS);
        ServicePriceVersionCreateRequest request = new ServicePriceVersionCreateRequest(
                "LAB_TEST", testId, null, null, new BigDecimal("350.0000"),
                null, "Scheduled revision", future);
        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(BusinessValidationException.class)
                .hasFieldOrPropertyWithValue("code", "LAB_PRICING_PREVIEW_REQUIRED");
        verify(versionRepository, never()).saveAndFlush(any());
        verify(versionRepository, never()).save(any());
        verify(labTestMasterRepository, never()).save(any());
        assertThat(test.getPrice()).isEqualByComparingTo("300");
    }

    @Test
    void legacyDoctorFeeWriteRequiresPairedPreviewAndPublication() {
        when(authorization.requireOrganizationId()).thenReturn(organizationId);

        ServicePriceVersionCreateRequest request = new ServicePriceVersionCreateRequest(
                "DOCTOR_FEE", UUID.randomUUID(), null, null, new BigDecimal("500"),
                null, null, null);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(BusinessValidationException.class)
                .hasFieldOrPropertyWithValue("code", "PAIRED_FEE_PUBLICATION_REQUIRED");
    }

    @Test
    void createDoctorFeeRejectsBranchOwnedByAnotherOrganization() {
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        UUID branchId = UUID.randomUUID();
        Branch branch = mock(Branch.class);
        Organization otherOrg = mock(Organization.class);
        when(branchRepository.findById(branchId)).thenReturn(Optional.of(branch));
        when(branch.getOrganization()).thenReturn(otherOrg);
        when(otherOrg.getId()).thenReturn(UUID.randomUUID());

        ServicePriceVersionCreateRequest request = new ServicePriceVersionCreateRequest(
                "DOCTOR_FEE", UUID.randomUUID(), branchId, null, new BigDecimal("500"),
                null, null, null);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(AuthorizationException.class);
    }

    @Test
    void cancelRejectsActiveVersion() {
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        UUID versionId = UUID.randomUUID();
        ServicePriceVersion active = new ServicePriceVersion();
        active.setId(versionId);
        active.setOrganizationId(organizationId);
        active.setStatus(ServicePriceVersion.STATUS_ACTIVE);
        when(versionRepository.findByIdAndOrganizationId(versionId, organizationId))
                .thenReturn(Optional.of(active));

        assertThatThrownBy(() -> service.cancel(versionId))
                .isInstanceOf(BusinessValidationException.class)
                .hasFieldOrPropertyWithValue("code", "PRICE_VERSION_NOT_CANCELLABLE");
        verify(versionRepository, never()).save(any());
    }

    @Test
    void cancelSucceedsForScheduledVersion() {
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        UUID versionId = UUID.randomUUID();
        UUID testId = UUID.randomUUID();
        ServicePriceVersion scheduled = new ServicePriceVersion();
        scheduled.setId(versionId);
        scheduled.setOrganizationId(organizationId);
        scheduled.setServiceKind(ServicePriceVersion.KIND_LAB_TEST);
        scheduled.setServiceId(testId);
        scheduled.setStatus(ServicePriceVersion.STATUS_SCHEDULED);
        when(versionRepository.findByIdAndOrganizationId(versionId, organizationId))
                .thenReturn(Optional.of(scheduled));
        when(versionRepository.save(any(ServicePriceVersion.class))).thenAnswer(invocation -> invocation.getArgument(0));
        LabTestMaster test = new LabTestMaster();
        test.setId(testId);
        test.setName("Urine Routine");
        test.setCode("LAB-URINE");
        when(labTestMasterRepository.findById(testId)).thenReturn(Optional.of(test));

        ServicePriceVersionResponse response = service.cancel(versionId);

        assertThat(response.status()).isEqualTo(ServicePriceVersion.STATUS_CANCELLED);
        verify(versionRepository).save(scheduled);
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void catalogActivatesDueScheduledVersionsBeforeListing() {
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        UUID testId = UUID.randomUUID();
        ServicePriceVersion due = new ServicePriceVersion();
        due.setId(UUID.randomUUID());
        due.setOrganizationId(organizationId);
        due.setServiceKind(ServicePriceVersion.KIND_LAB_TEST);
        due.setServiceId(testId);
        due.setStatus(ServicePriceVersion.STATUS_SCHEDULED);
        due.setEffectiveFrom(Instant.now().minus(1, ChronoUnit.HOURS));
        due.setPrice(new BigDecimal("250.0000"));
        when(versionRepository.findDue(eq(organizationId),
                eq(ServicePriceVersion.STATUS_SCHEDULED), any(Instant.class)))
                .thenReturn(List.of(due));
        when(versionRepository.findActive(eq(ServicePriceVersion.KIND_LAB_TEST), eq(testId),
                isNull(), isNull(), eq(ServicePriceVersion.STATUS_ACTIVE)))
                .thenReturn(Optional.empty());
        when(versionRepository.findVersions(eq(organizationId),
                eq(ServicePriceVersion.KIND_LAB_TEST), isNull(), isNull(),
                eq(ServicePriceVersion.STATUS_ACTIVE))).thenReturn(List.of(due));
        when(versionRepository.findVersions(eq(organizationId),
                eq(ServicePriceVersion.KIND_LAB_TEST), isNull(), isNull(),
                eq(ServicePriceVersion.STATUS_SCHEDULED))).thenReturn(List.of());

        LabTestMaster test = new LabTestMaster();
        test.setId(testId);
        test.setName("HbA1c");
        test.setCode("LAB-HBA1C");
        test.setPrice(new BigDecimal("200.0000"));
        when(labTestMasterRepository.listForOwner(eq(organizationId), isNull(), isNull()))
                .thenReturn(List.of(test));
        when(labTestMasterRepository.findById(testId)).thenReturn(Optional.of(test));

        PricingCatalogResponse catalog = service.getCatalog("LAB_TEST", null, null);

        assertThat(due.getStatus()).isEqualTo(ServicePriceVersion.STATUS_ACTIVE);
        assertThat(catalog.items()).hasSize(1);
        assertThat(catalog.items().get(0).currentPrice()).isEqualByComparingTo("250");
        assertThat(catalog.items().get(0).activeVersionId()).isEqualTo(due.getId());
    }

    @Test
    void catalogRejectsUnknownServiceKind() {
        when(authorization.requireOrganizationId()).thenReturn(organizationId);

        assertThatThrownBy(() -> service.getCatalog("PHARMACY", null, null))
                .isInstanceOf(BusinessValidationException.class)
                .hasFieldOrPropertyWithValue("code", "PRICING_INVALID_KIND");
    }

    @Test
    void doctorCatalogFallsBackToDoctorFeeRowWhenNoVersionExists() {
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        UUID branchId = UUID.randomUUID();
        Branch branch = mock(Branch.class);
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(organizationId);
        when(branchRepository.findById(branchId)).thenReturn(Optional.of(branch));
        when(branch.getOrganization()).thenReturn(organization);
        when(versionRepository.findDue(eq(organizationId), eq(ServicePriceVersion.STATUS_SCHEDULED),
                any(Instant.class))).thenReturn(List.of());
        when(versionRepository.findVersions(eq(organizationId),
                eq(ServicePriceVersion.KIND_DOCTOR_FEE), isNull(), eq(branchId),
                eq(ServicePriceVersion.STATUS_ACTIVE))).thenReturn(List.of());
        when(versionRepository.findVersions(eq(organizationId),
                eq(ServicePriceVersion.KIND_DOCTOR_FEE), any(UUID.class), eq(branchId),
                eq(ServicePriceVersion.STATUS_SCHEDULED))).thenReturn(List.of());

        UUID doctorId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        DoctorProfile doctor = new DoctorProfile();
        doctor.setId(doctorId);
        doctor.setUserId(userId);
        doctor.setSpecialization("Cardiology");
        when(doctorProfileRepository.findByOrganization(organizationId, null))
                .thenReturn(List.of(doctor));
        User user = mock(User.class);
        when(user.getFirstName()).thenReturn("Asha");
        when(user.getLastName()).thenReturn("Verma");
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(staffInvitationRepository.findFirstByUserIdAndRoleCodeIgnoreCaseOrderByCreatedAtDesc(userId, "DOCTOR"))
                .thenReturn(Optional.empty());
        when(doctorFeeRepository
                .findFirstByDoctorIdAndBranchIdAndAppointmentTypeIdIsNullOrderByEffectiveFromDesc(
                        doctorId, branchId))
                .thenReturn(Optional.empty());

        PricingCatalogResponse catalog = service.getCatalog("doctor_fee", branchId, null);

        assertThat(catalog.items()).hasSize(1);
        PricingCatalogResponse.CatalogItem item = catalog.items().get(0);
        assertThat(item.name()).isEqualTo("Dr. Asha Verma");
        assertThat(item.specialization()).isEqualTo("Cardiology");
        assertThat(item.currentPrice()).isNull();
        assertThat(item.activeVersionId()).isNull();
        assertThat(item.pricingStatus()).isEqualTo("PRICING_REQUIRED");
        assertThat(item.upcomingPrice()).isNull();
    }

    @Test
    void doctorCatalogExposesUpcomingDefaultFee() {
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        UUID branchId = UUID.randomUUID();
        Branch branch = mock(Branch.class);
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(organizationId);
        when(branchRepository.findById(branchId)).thenReturn(Optional.of(branch));
        when(branch.getOrganization()).thenReturn(organization);
        when(versionRepository.findDue(eq(organizationId), eq(ServicePriceVersion.STATUS_SCHEDULED), any()))
                .thenReturn(List.of());
        when(versionRepository.findVersions(eq(organizationId), eq(ServicePriceVersion.KIND_DOCTOR_FEE),
                isNull(), eq(branchId), eq(ServicePriceVersion.STATUS_ACTIVE))).thenReturn(List.of());
        UUID doctorId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        DoctorProfile doctor = new DoctorProfile();
        doctor.setId(doctorId);
        doctor.setUserId(userId);
        when(doctorProfileRepository.findByOrganization(organizationId, null)).thenReturn(List.of(doctor));
        User user = mock(User.class);
        when(user.getFirstName()).thenReturn("Asha");
        when(user.getLastName()).thenReturn("Verma");
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(staffInvitationRepository.findFirstByUserIdAndRoleCodeIgnoreCaseOrderByCreatedAtDesc(userId, "DOCTOR"))
                .thenReturn(Optional.empty());
        when(doctorFeeRepository.findFirstByDoctorIdAndBranchIdAndAppointmentTypeIdIsNullOrderByEffectiveFromDesc(
                doctorId, branchId)).thenReturn(Optional.empty());
        ServicePriceVersion scheduled = new ServicePriceVersion();
        scheduled.setPrice(new BigDecimal("600"));
        scheduled.setEffectiveFrom(Instant.now().plus(3, ChronoUnit.DAYS));
        when(versionRepository.findVersions(organizationId, ServicePriceVersion.KIND_DOCTOR_FEE,
                doctorId, branchId, ServicePriceVersion.STATUS_SCHEDULED)).thenReturn(List.of(scheduled));

        PricingCatalogResponse catalog = service.getCatalog("DOCTOR_FEE", branchId, null);

        assertThat(catalog.items()).singleElement().satisfies(item -> {
            assertThat(item.pricingStatus()).isEqualTo("PRICING_REQUIRED");
            assertThat(item.upcomingPrice()).isEqualByComparingTo("600");
            assertThat(item.upcomingEffectiveFrom()).isEqualTo(scheduled.getEffectiveFrom());
        });
    }
}
