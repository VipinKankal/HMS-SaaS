package com.hms.modules.pricing.service;

import com.hms.modules.radiology.service.RadiologyBillingService;
import com.hms.modules.ipdpackage.service.IpdPackageServiceCoverage;
import com.hms.modules.audit.service.AuditService;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RadiologyPackageBillingTest {
    @Test
    void includedImagingConsumesExistingCoverageAndPostsNoExtraAmount() {
        var jdbc = mock(JdbcTemplate.class);
        var auth = mock(AuthorizationService.class);
        var pricing = mock(RadiologyPricing.class);
        var coverage = mock(IpdPackageServiceCoverage.class);
        UUID org = UUID.randomUUID(), branch = UUID.randomUUID(), order = UUID.randomUUID(),
                procedure = UUID.randomUUID(), patient = UUID.randomUUID(), admission = UUID.randomUUID(),
                version = UUID.randomUUID();
        when(auth.requireOrganizationId()).thenReturn(org);
        when(auth.requireBranchId()).thenReturn(branch);
        Map<String, Object> row = new HashMap<>(Map.of("organization_id", org, "branch_id", branch, "procedure_id",
                procedure, "patient_id", patient, "admission_id", admission, "status", "ORDERED"));
        when(jdbc.queryForList(startsWith("select o.*"), eq(order), eq(org), eq(branch))).thenReturn(List.of(row));
        when(jdbc.queryForObject(startsWith("select count(*) from patients"), eq(Integer.class), eq(patient), eq(org),
                eq(branch)))
                .thenReturn(1);
        when(jdbc.queryForObject(startsWith("select count(*) from admissions"), eq(Integer.class), eq(admission),
                eq(org), eq(branch), eq(patient))).thenReturn(1);
        when(jdbc.queryForList("select * from patient_charges where radiology_order_id=?", order))
                .thenReturn(List.of());
        when(jdbc.queryForMap(startsWith("select * from patient_charges where id="), any()))
                .thenReturn(Map.of("gross_amount", BigDecimal.ZERO));
        when(pricing.resolve(eq(org), eq(procedure), eq(branch), any())).thenReturn(
                new RadiologyPricing.Effective(version, new BigDecimal("1000"), "INR", null, Instant.now()));
        when(coverage.consume(admission, "RADIOLOGY", order, procedure, new BigDecimal("1000"), version))
                .thenReturn(true);
        var service = new RadiologyBillingService(jdbc, auth, pricing, mock(AuditService.class), coverage);
        assertThat(service.charge(order)).containsEntry("gross_amount", BigDecimal.ZERO);
        var amounts = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).update(startsWith("insert into patient_charges"), amounts.capture());
        assertThat((BigDecimal) amounts.getValue()[7]).isEqualByComparingTo("0");
        assertThat((BigDecimal) amounts.getValue()[8]).isEqualByComparingTo("0");
        verify(coverage).consume(admission, "RADIOLOGY", order, procedure, new BigDecimal("1000"), version);
    }
}
