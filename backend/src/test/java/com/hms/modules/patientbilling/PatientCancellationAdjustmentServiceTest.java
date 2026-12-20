package com.hms.modules.patientbilling;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.ipd.service.IpdFinancialService;
import com.hms.modules.patientbilling.service.PatientCancellationAdjustmentService;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;

@ExtendWith(MockitoExtension.class)
class PatientCancellationAdjustmentServiceTest {

        @Mock
        private JdbcTemplate jdbc;
        @Mock
        private AuthorizationService authorization;
        @Mock
        private AuditService audit;
        @Mock
        private IpdFinancialService ipdFinancial;

        @InjectMocks
        private PatientCancellationAdjustmentService service;

        @Test
        void cancellationCreditReducesDueWithoutGoingNegativeAndKeepsAudit() throws Exception {
                UUID organizationId = UUID.randomUUID();
                UUID branchId = UUID.randomUUID();
                UUID patientId = UUID.randomUUID();
                UUID chargeId = UUID.randomUUID();
                UUID billId = UUID.randomUUID();
                UUID actorId = UUID.randomUUID();
                when(jdbc.queryForObject(contains("count(*) from patient_charges"), eq(Integer.class),
                                any(Object[].class)))
                                .thenReturn(1);
                when(jdbc.queryForObject(contains("c.status='BILLED'"), eq(Integer.class), any(Object[].class)))
                                .thenReturn(0);
                when(jdbc.query(anyString(), org.mockito.ArgumentMatchers.<RowMapper<Object>>any(),
                                any(Object[].class)))
                                .thenAnswer(invocation -> {
                                        RowMapper<Object> mapper = invocation.getArgument(1);
                                        ResultSet resultSet = mock(ResultSet.class);
                                        when(resultSet.getObject("bill_id", UUID.class)).thenReturn(billId);
                                        when(resultSet.getObject("organization_id", UUID.class))
                                                        .thenReturn(organizationId);
                                        when(resultSet.getObject("branch_id", UUID.class)).thenReturn(branchId);
                                        when(resultSet.getObject("patient_id", UUID.class)).thenReturn(patientId);
                                        when(resultSet.getObject("admission_id", UUID.class)).thenReturn(null);
                                        when(resultSet.getBigDecimal("credit_amount"))
                                                        .thenReturn(new BigDecimal("75.00"));
                                        return List.of(mapper.mapRow(resultSet, 0));
                                });
                when(jdbc.queryForMap(anyString(), any(Object[].class))).thenReturn(Map.of(
                                "organization_id", organizationId,
                                "branch_id", branchId,
                                "patient_id", patientId,
                                "status", "ISSUED",
                                "grand_total", new BigDecimal("100.00"),
                                "outstanding_amount", new BigDecimal("50.00")));
                when(jdbc.queryForList(contains("patient_adjustments where id=?"), any(Object[].class)))
                                .thenReturn(List.of());
                when(jdbc.queryForObject(contains("select coalesce(sum(case"), eq(BigDecimal.class), eq(billId)))
                                .thenReturn(BigDecimal.ZERO);
                when(authorization.currentUserId()).thenReturn(actorId);

                service.creditCancelledClinicalCharges(
                                "LAB", UUID.randomUUID(), organizationId, branchId, patientId, List.of(chargeId),
                                "Ordered in error");

                verify(authorization).requireRole("HOSPITAL_OWNER");
                verify(jdbc).update(contains("update patient_bills set outstanding_amount"),
                                eq(BigDecimal.ZERO), eq(billId));
                verify(jdbc).update(contains("insert into patient_adjustments"),
                                any(Object.class), eq(billId), eq(new BigDecimal("75.00")), eq("Ordered in error"),
                                eq(actorId), eq(actorId));
                verify(audit).record(any(AuditService.AuditEntry.class));
                verify(ipdFinancial, never()).entry(any(), any());
        }

        @Test
        void cancellationReasonIsRequiredBeforeAnyFinancialMutation() {
                assertThatThrownBy(() -> service.creditCancelledClinicalCharges(
                                "LAB", UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                                UUID.randomUUID(), List.of(UUID.randomUUID()), " "))
                                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class);
                verify(jdbc, never()).queryForObject(anyString(), eq(Integer.class), any(Object[].class));
        }
}
