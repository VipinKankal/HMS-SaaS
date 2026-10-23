package com.hms.modules.owner;

import com.hms.modules.pricing.repository.ServicePriceVersionRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.mockito.Mockito.when;

import com.hms.modules.appointment.repository.AppointmentRepository;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
import com.hms.modules.laboratory.entity.LabTestMaster;
import com.hms.modules.laboratory.repository.LabOrderItemRepository;
import com.hms.modules.laboratory.repository.LabTestMasterRepository;
import com.hms.modules.master.repository.ServiceMasterRepository;
import com.hms.modules.opd.repository.OpdVisitRepository;
import com.hms.modules.pricing.dto.response.PricingImpactResponse;
import com.hms.modules.pricing.service.OwnerPricingImpactService;
import com.hms.modules.patientbilling.repository.PatientBillItemRepository;
import com.hms.modules.patientbilling.repository.PatientRefundRepository;
import com.hms.modules.pricing.entity.ServicePriceVersion;
import com.hms.modules.pricing.repository.ServicePriceVersionRepository;
import com.hms.modules.radiology.repository.RadiologyOrderRepository;
import com.hms.modules.radiology.repository.RadiologyProcedureRepository;
import com.hms.modules.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class OwnerPricingImpactServiceTest {

    @Mock private ServicePriceVersionRepository versionRepository;
    @Mock private LabTestMasterRepository labTestMasterRepository;
    @Mock private RadiologyProcedureRepository radiologyProcedureRepository;
    @Mock private DoctorProfileRepository doctorProfileRepository;
    @Mock private UserRepository userRepository;
    @Mock private ServiceMasterRepository serviceMasterRepository;
    @Mock private PatientBillItemRepository patientBillItemRepository;
    @Mock private PatientRefundRepository patientRefundRepository;
    @Mock private LabOrderItemRepository labOrderItemRepository;
    @Mock private RadiologyOrderRepository radiologyOrderRepository;
    @Mock private AppointmentRepository appointmentRepository;
    @Mock private OpdVisitRepository opdVisitRepository;

    private OwnerPricingImpactService service;

    private final UUID organizationId = UUID.randomUUID();
    private final UUID versionId = UUID.randomUUID();
    private final UUID testId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new OwnerPricingImpactService(
                versionRepository, labTestMasterRepository, radiologyProcedureRepository,
                doctorProfileRepository, userRepository, serviceMasterRepository,
                patientBillItemRepository, patientRefundRepository, labOrderItemRepository,
                radiologyOrderRepository, appointmentRepository, opdVisitRepository);
    }

    private ServicePriceVersion labVersion() {
        ServicePriceVersion version = new ServicePriceVersion();
        version.setId(versionId);
        version.setOrganizationId(organizationId);
        version.setServiceKind(ServicePriceVersion.KIND_LAB_TEST);
        version.setServiceId(testId);
        version.setStatus(ServicePriceVersion.STATUS_ACTIVE);
        version.setPreviousPrice(new BigDecimal("150.0000"));
        version.setPrice(new BigDecimal("200.0000"));
        version.setCurrencyCode("INR");
        version.setEffectiveFrom(Instant.now().minus(10, ChronoUnit.DAYS));
        return version;
    }

    @Test
    void impactSeparatesBilledCollectedAndRefunded() {
        when(versionRepository.findByIdAndOrganizationId(versionId, organizationId))
                .thenReturn(Optional.of(labVersion()));
        LabTestMaster test = new LabTestMaster();
        test.setId(testId);
        test.setName("Complete Blood Count");
        test.setCode("LAB-CBC");
        when(labTestMasterRepository.findById(testId)).thenReturn(Optional.of(test));
        when(labOrderItemRepository.aggregateForOwner(eq(testId), eq(organizationId), isNull(),
                any(Instant.class), any(Instant.class)))
                .thenReturn(java.util.Collections.singletonList(new Object[]{5L, new BigDecimal("1000")}));

        UUID billableId = UUID.randomUUID();
        when(serviceMasterRepository.findBillableIdsByCode(organizationId, "LAB-CBC"))
                .thenReturn(List.of(billableId));

        UUID bill1 = UUID.randomUUID();
        UUID bill2 = UUID.randomUUID();
        when(patientBillItemRepository.findImpactItems(eq(organizationId), isNull(),
                eq(List.of(billableId)), any(Instant.class), any(Instant.class)))
                .thenReturn(List.of(
                        new Object[]{bill1, new BigDecimal("400"), new BigDecimal("1000"), new BigDecimal("1000")},
                        new Object[]{bill2, new BigDecimal("100"), new BigDecimal("500"), new BigDecimal("250")}));

        when(patientRefundRepository.sumCommittedByBillId(eq(bill1),
                eq(List.of("APPROVED", "PROCESSED")))).thenReturn(new BigDecimal("200"));
        when(patientRefundRepository.sumCommittedByBillId(eq(bill2),
                eq(List.of("APPROVED", "PROCESSED")))).thenReturn(BigDecimal.ZERO);

        PricingImpactResponse impact = service.computeImpact(organizationId, versionId, null, null);

        assertThat(impact.usageCount()).isEqualTo(5);
        assertThat(impact.orderedValue()).isEqualByComparingTo("1000");
        assertThat(impact.billedAmount()).isEqualByComparingTo("500");
        // bill1: 1000 * (400/1000) = 400; bill2: 250 * (100/500) = 50
        assertThat(impact.collectedAmount()).isEqualByComparingTo("450");
        // bill1: 200 * 0.4 = 80; bill2: 0
        assertThat(impact.refundedAmount()).isEqualByComparingTo("80");
        assertThat(impact.netCollectedAmount()).isEqualByComparingTo("370");
        assertThat(impact.billCount()).isEqualTo(2);
        assertThat(impact.linkedBillableServices()).isEqualTo(1);
        assertThat(impact.previousPrice()).isEqualByComparingTo("150");
        assertThat(impact.currentPrice()).isEqualByComparingTo("200");
        assertThat(impact.periodStart()).isEqualTo(impact.effectiveFrom());
    }

    @Test
    void impactReportsZeroMoneyWhenServiceNotLinkedToBillingButStillCountsUsage() {
        when(versionRepository.findByIdAndOrganizationId(versionId, organizationId))
                .thenReturn(Optional.of(labVersion()));
        LabTestMaster test = new LabTestMaster();
        test.setId(testId);
        test.setName("Unlinked Panel");
        test.setCode("LAB-UNLINKED");
        when(labTestMasterRepository.findById(testId)).thenReturn(Optional.of(test));
        when(labOrderItemRepository.aggregateForOwner(eq(testId), eq(organizationId), isNull(),
                any(Instant.class), any(Instant.class)))
                .thenReturn(java.util.Collections.singletonList(new Object[]{3L, new BigDecimal("600")}));
        when(serviceMasterRepository.findBillableIdsByCode(organizationId, "LAB-UNLINKED"))
                .thenReturn(List.of());

        PricingImpactResponse impact = service.computeImpact(organizationId, versionId, null, null);

        assertThat(impact.usageCount()).isEqualTo(3);
        assertThat(impact.linkedBillableServices()).isZero();
        assertThat(impact.billCount()).isZero();
        assertThat(impact.billedAmount()).isEqualByComparingTo("0");
        assertThat(impact.collectedAmount()).isEqualByComparingTo("0");
        assertThat(impact.refundedAmount()).isEqualByComparingTo("0");
        assertThat(impact.netCollectedAmount()).isEqualByComparingTo("0");
    }

    @Test
    void impactRejectsVersionFromAnotherOrganization() {
        when(versionRepository.findByIdAndOrganizationId(versionId, organizationId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.computeImpact(organizationId, versionId, null, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasFieldOrPropertyWithValue("code", "PRICE_VERSION_NOT_FOUND");
    }

    @Test
    void impactRejectsInvertedPeriod() {
        when(versionRepository.findByIdAndOrganizationId(versionId, organizationId))
                .thenReturn(Optional.of(labVersion()));

        Instant start = Instant.now();
        Instant end = start.minus(1, ChronoUnit.DAYS);

        assertThatThrownBy(() -> service.computeImpact(organizationId, versionId, start, end))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                .hasFieldOrPropertyWithValue("code", "PRICING_IMPACT_INVALID_PERIOD");
    }

    @Test
    void impactCountsRadiologyOrdersAndEstimatesValueAtVersionPrice() {
        ServicePriceVersion version = new ServicePriceVersion();
        version.setId(versionId);
        version.setOrganizationId(organizationId);
        version.setServiceKind(ServicePriceVersion.KIND_RADIOLOGY_PROCEDURE);
        version.setServiceId(UUID.randomUUID());
        version.setStatus(ServicePriceVersion.STATUS_ACTIVE);
        version.setPrice(new BigDecimal("1200.0000"));
        version.setCurrencyCode("INR");
        version.setEffectiveFrom(Instant.now().minus(5, ChronoUnit.DAYS));
        when(versionRepository.findByIdAndOrganizationId(versionId, organizationId))
                .thenReturn(Optional.of(version));
        UUID procedureId = version.getServiceId();
        when(radiologyProcedureRepository.findById(procedureId)).thenReturn(Optional.empty());
        when(radiologyOrderRepository.countForOwner(eq(procedureId), eq(organizationId), isNull(),
                any(Instant.class), any(Instant.class))).thenReturn(4L);

        PricingImpactResponse impact = service.computeImpact(organizationId, versionId, null, null);

        assertThat(impact.usageCount()).isEqualTo(4);
        assertThat(impact.estimatedValue()).isEqualByComparingTo("4800");
        assertThat(impact.billedAmount()).isEqualByComparingTo("0");
        assertThat(impact.serviceCode()).isNull();
    }
}
