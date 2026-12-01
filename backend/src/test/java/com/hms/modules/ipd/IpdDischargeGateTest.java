package com.hms.modules.ipd;

import com.hms.common.exception.BusinessValidationException;
import com.hms.modules.ipd.service.IpdBillingService;
import com.hms.modules.ipd.service.IpdDischargeGate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.jdbc.core.JdbcTemplate;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IpdDischargeGateTest {

    @Mock private JdbcTemplate jdbc;
    @Mock private IpdBillingService billing;

    private IpdDischargeGate gate;
    private UUID admissionId;

    @BeforeEach
    void setUp() {
        gate = new IpdDischargeGate(jdbc, billing);
        admissionId = UUID.randomUUID();
        when(billing.admission(admissionId, true)).thenReturn(Map.of(
                "organization_id", UUID.randomUUID(),
                "branch_id", UUID.randomUUID()));
    }

    @Test
    void medicalClearanceMustBeApproved() {
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), any(Object[].class))).thenReturn(false);

        assertThatThrownBy(() -> gate.medical(admissionId))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(exception -> org.assertj.core.api.Assertions.assertThat(
                        ((BusinessValidationException) exception).getCode())
                        .isEqualTo("IPD_MEDICAL_CLEARANCE_REQUIRED"));

        verify(billing, never()).requireSettlement(admissionId);
    }

    @Test
    void fullyAutomaticSettlementGateRequiresMedicalClearanceThenSettlement() {
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), any(Object[].class))).thenReturn(true);
        doThrow(new BusinessValidationException("IPD_BILLING_REVIEW_REQUIRED", "Balance remains unsettled"))
                .when(billing).requireSettlement(admissionId);

        assertThatThrownBy(() -> gate.finalization(admissionId))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(exception -> org.assertj.core.api.Assertions.assertThat(
                        ((BusinessValidationException) exception).getCode())
                        .isEqualTo("IPD_BILLING_REVIEW_REQUIRED"));

        verify(billing).requireSettlement(admissionId);
    }
}
