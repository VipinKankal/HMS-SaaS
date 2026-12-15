package com.hms.modules.ipd;

import com.hms.common.exception.BusinessValidationException;
import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.ipd.service.IpdBillingService;
import com.hms.modules.ipd.service.IpdTariffSnapshots;
import com.hms.modules.pricing.service.IpdPricingService;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
    void emergencyLookupSupportsEnumCodesAndLegacyMasterCodes() {
        UUID admissionId = UUID.randomUUID();
        when(pricing.resolve(any(), anyString(), any(), any(), any())).thenReturn(null);
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq(admissionId))).thenReturn(true);

        assertThatCode(() -> service.admission(admission(admissionId))).doesNotThrowAnyException();

        org.mockito.ArgumentCaptor<String> query = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(jdbc).queryForObject(query.capture(), eq(Boolean.class), eq(admissionId));
        assertThat(query.getValue()).contains("a.admission_type_code = 'EMERGENCY'")
                .contains("from admission_types t")
                .contains("upper(t.code) = 'EMERGENCY'");
    }

    @Test
    void nonEmergencyAdmissionStillRequiresPublishedAdmissionPricing() {
        UUID admissionId = UUID.randomUUID();
        when(pricing.resolve(any(), anyString(), any(), any(), any())).thenReturn(null);
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq(admissionId))).thenReturn(false);

        assertThatThrownBy(() -> service.admission(admission(admissionId)))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("Standard admission pricing requires Owner publication");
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
