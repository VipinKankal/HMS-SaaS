package com.hms.modules.ipd;

import com.hms.modules.ipd.dto.request.AdmissionRequest;
import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.ipd.service.IpdBillingService;
import com.hms.modules.ipd.service.IpdTariffSnapshots;
import com.hms.modules.pricing.service.IpdPricingService;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

class IpdTariffSnapshotsTest {
    private final IpdPricingService pricing = org.mockito.Mockito.mock(IpdPricingService.class);
    private final JdbcTemplate jdbc = org.mockito.Mockito.mock(JdbcTemplate.class);
    private final IpdBillingService billing = org.mockito.Mockito.mock(IpdBillingService.class);
    private final IpdTariffSnapshots service = new IpdTariffSnapshots(pricing, jdbc, billing);

    @Test
    void missingAllAdmissionPricingUsesZeroPendingBillingFallback() {
        UUID admissionId = UUID.randomUUID();
        when(pricing.resolve(any(), anyString(), any(), any(), any())).thenReturn(null);
        when(billing.postAdmission(any(Admission.class), any(), any()))
                .thenReturn(IpdBillingService.AdmissionBillingResult.billed(
                        UUID.randomUUID(), "BL-TEST", BigDecimal.ZERO, BigDecimal.ZERO,
                        BigDecimal.ZERO));

        IpdBillingService.AdmissionBillingResult result =
                service.admission(admission(admissionId));

        assertThat(result.billingStatus()).isEqualTo("BILLED");
        org.mockito.Mockito.verify(billing).postAdmission(any(Admission.class), any(), any());
    }

    @Test
    void separateAdmissionPricingMissingDoesNotUseBedRateAsAdmissionCharge() {
        UUID admissionId = UUID.randomUUID();
        UUID bedId = UUID.randomUUID();
        Admission admission = admission(admissionId);
        admission.setAdmissionTypeCode("ELECTIVE");
        admission.setAdmittedAt(Instant.parse("2026-12-17T12:00:00Z"));
        IpdPricingService.Effective accommodation = new IpdPricingService.Effective(
                UUID.randomUUID(), new BigDecimal("1999.0000"), "INR", admission.getBranchId(),
                admission.getAdmittedAt(), "IPD_BED", bedId, UUID.randomUUID());
        when(pricing.resolve(any(), anyString(), any(), any(), any())).thenReturn(null);
        when(pricing.accommodation(admission.getOrganizationId(), admission.getBranchId(), bedId,
                admission.getAdmittedAt())).thenReturn(accommodation);
        when(jdbc.queryForMap(anyString(), eq(admissionId))).thenReturn(java.util.Map.of(
                "amount", new BigDecimal("1999.0000"), "currency_code", "INR",
                "scope_branch_id", admission.getBranchId()));
        when(billing.postAdmission(any(Admission.class), any(), any()))
                .thenReturn(IpdBillingService.AdmissionBillingResult.billed(
                        UUID.randomUUID(), "BL-TEST", new BigDecimal("1999.0000"),
                        BigDecimal.ZERO, new BigDecimal("1999.0000")));

        AdmissionRequest request = new AdmissionRequest(UUID.randomUUID(), null, "ELECTIVE", null,
                bedId, "Observation");
        IpdBillingService.AdmissionBillingResult result = service.admission(admission, request);

        assertThat(result.totalCharges()).isEqualByComparingTo("1999.0000");
        org.mockito.Mockito.verify(pricing).accommodation(
                admission.getOrganizationId(), admission.getBranchId(), bedId, admission.getAdmittedAt());
    }

    private static Admission admission(UUID id) {
        Admission admission = new Admission();
        admission.setId(id);
        admission.setOrganizationId(UUID.randomUUID());
        admission.setBranchId(UUID.randomUUID());
        admission.setAdmissionTypeCode(com.hms.modules.ipd.enums.AdmissionType.EMERGENCY.name());
        return admission;
    }
}
