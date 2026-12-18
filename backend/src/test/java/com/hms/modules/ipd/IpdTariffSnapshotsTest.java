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
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IpdTariffSnapshotsTest {
    private final IpdPricingService pricing = org.mockito.Mockito.mock(IpdPricingService.class);
    private final JdbcTemplate jdbc = org.mockito.Mockito.mock(JdbcTemplate.class);
    private final IpdBillingService billing = org.mockito.Mockito.mock(IpdBillingService.class);
    private final IpdTariffSnapshots service = new IpdTariffSnapshots(pricing, jdbc, billing);

    @Test
    void missingAllAdmissionPricingReturnsPendingReview() {
        UUID admissionId = UUID.randomUUID();
        when(pricing.resolve(any(), anyString(), any(), any(), any())).thenReturn(null);

        IpdBillingService.AdmissionBillingResult result = service.admission(admission(admissionId));

        assertThat(result.financialReviewRequired()).isTrue();
    }

    @Test
    void nonEmergencyAdmissionUsesEffectiveBedPricingWhenSeparateAdmissionPricingIsMissing() {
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
        when(jdbc.queryForMap(anyString(), eq(admissionId))).thenReturn(java.util.Map.of());

        AdmissionRequest request = new AdmissionRequest(UUID.randomUUID(), null, "ELECTIVE", null,
                bedId, "Observation");
        assertThatCode(() -> service.admission(admission, request)).doesNotThrowAnyException();

        verify(pricing).accommodation(admission.getOrganizationId(), admission.getBranchId(), bedId,
                admission.getAdmittedAt());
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
