package com.hms.modules.laboratory;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.laboratory.entity.*;
import com.hms.modules.laboratory.repository.*;
import com.hms.modules.laboratory.service.LabOrderBillingService;
import com.hms.modules.patientbilling.service.PatientBillService;
import com.hms.modules.patientbilling.entity.PatientCharge;
import com.hms.modules.patientbilling.repository.PatientChargeRepository;
import com.hms.security.AuthorizationService;
import com.hms.modules.ipdpackage.service.IpdPackageServiceCoverage;
import com.hms.modules.pricing.service.LaboratoryPricing;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import java.math.BigDecimal;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class LaboratoryBillingSnapshotTest {
    LabOrderItemRepository items = mock(LabOrderItemRepository.class);
    LabOrderRepository orders = mock(LabOrderRepository.class);
    PatientChargeRepository charges = mock(PatientChargeRepository.class);
    AuthorizationService auth = mock(AuthorizationService.class);
    AuditService audit = mock(AuditService.class);
    JdbcTemplate jdbc = mock(JdbcTemplate.class);
    IpdPackageServiceCoverage ipdPackages = mock(IpdPackageServiceCoverage.class);
    LaboratoryPricing pricing = mock(LaboratoryPricing.class);
    PatientBillService patientBills = mock(PatientBillService.class);
    LabOrderBillingService service;
    LabOrder order = new LabOrder();
    LabOrderItem item = new LabOrderItem();

    @BeforeEach
    void fixture() {
        service = new LabOrderBillingService(
                items, orders, charges, auth, audit, jdbc, ipdPackages, pricing, patientBills);
        order.setId(UUID.randomUUID());
        order.setOrganizationId(UUID.randomUUID());
        order.setBranchId(UUID.randomUUID());
        order.setStatus("ORDERED");
        item.setId(UUID.randomUUID());
        item.setLabOrderId(order.getId());
        item.setPricingVersionId(UUID.randomUUID());
        item.setPriceSnapshot(new BigDecimal("125.50"));
        when(items.findById(item.getId())).thenReturn(Optional.of(item));
        when(orders.findById(order.getId())).thenReturn(Optional.of(order));
        when(auth.requireBranchId()).thenReturn(order.getBranchId());
    }

    @Test
    void preservesOrderSnapshot() {
        assertThat(service.previewCharge(item.getId()).finalAmount()).isEqualByComparingTo("125.50");
    }

    @Test
    void retriesReturnExistingCharge() {
        PatientCharge existing = new PatientCharge();
        when(charges.findByLaboratoryOrderItemId(item.getId())).thenReturn(existing);
        assertThat(service.createCharge(item.getId())).isSameAs(existing);
        verify(charges, never()).save(any());
        verifyNoInteractions(audit);
    }

    @Test
    void rejectsUnpricedOrders() {
        item.setPricingVersionId(null);
        assertThatThrownBy(() -> service.createCharge(item.getId())).hasMessageContaining("price");
        verify(charges, never()).save(any());
    }

    @Test
    void rejectsCancelledOrders() {
        order.setStatus("CANCELLED");
        assertThatThrownBy(() -> service.createCharge(item.getId())).hasMessageContaining("Cancelled");
    }

    @Test
    void rejectsCrossBranchReads() {
        when(auth.requireBranchId()).thenReturn(UUID.randomUUID());
        assertThatThrownBy(() -> service.isBillable(item.getId())).hasMessageContaining("another branch");
        verifyNoInteractions(charges);
    }

    @Test
    void rejectsCrossTenantReads() {
        doThrow(new com.hms.common.exception.AuthorizationException("DENIED", "Other hospital")).when(auth)
                .requireOrganizationMatch(order.getOrganizationId());
        assertThatThrownBy(() -> service.previewCharge(item.getId())).hasMessageContaining("Other hospital");
        verifyNoInteractions(charges);
    }
}
