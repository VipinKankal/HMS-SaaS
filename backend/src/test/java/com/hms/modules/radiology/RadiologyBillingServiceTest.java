package com.hms.modules.radiology;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.hms.common.exception.BusinessValidationException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.ipdpackage.service.IpdPackageServiceCoverage;
import com.hms.modules.patientbilling.service.PatientBillService;
import com.hms.modules.pricing.service.RadiologyPricing;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;

@ExtendWith(MockitoExtension.class)
class RadiologyBillingServiceTest {

    @Mock private JdbcTemplate jdbc;
    @Mock private AuthorizationService authorizationService;
    @Mock private RadiologyPricing pricing;
    @Mock private AuditService auditService;
    @Mock private IpdPackageServiceCoverage ipdPackages;
    @Mock private PatientBillService patientBills;

    @InjectMocks private com.hms.modules.radiology.service.RadiologyBillingService service;

    @Test
    void validatesPatientAssociationAndEffectiveBranchPriceBeforeCreatingOrder() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID procedureId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(pricing.resolve(eq(organizationId), eq(procedureId), eq(branchId), any(Instant.class)))
                .thenReturn(new RadiologyPricing.Effective(
                        UUID.randomUUID(), new BigDecimal("125.0000"), "INR", branchId, Instant.now()));

        service.validateOrderRequest(patientId, null, null, procedureId);

        verify(patientBills).validateClinicalOrderAssociation(patientId, null, null);
    }

    @Test
    void rejectsMissingEffectivePriceBeforeCreatingOrder() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID procedureId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(pricing.resolve(eq(organizationId), eq(procedureId), eq(branchId), any(Instant.class)))
                .thenReturn(null);

        assertThatThrownBy(() -> service.validateOrderRequest(UUID.randomUUID(), null, null, procedureId))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("price");
    }
}
