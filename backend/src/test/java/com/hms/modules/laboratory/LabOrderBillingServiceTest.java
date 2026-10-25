package com.hms.modules.laboratory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.hms.common.exception.BusinessValidationException;
import com.hms.security.AuthorizationService;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.laboratory.entity.LabOrder;
import com.hms.modules.laboratory.entity.LabOrderItem;
import com.hms.modules.laboratory.repository.LabOrderItemRepository;
import com.hms.modules.laboratory.repository.LabOrderRepository;
import com.hms.modules.laboratory.service.LabOrderBillingService;
import com.hms.modules.patientbilling.entity.PatientCharge;
import com.hms.modules.patientbilling.repository.PatientChargeRepository;

@ExtendWith(MockitoExtension.class)
class LabOrderBillingServiceTest {

    @Mock private LabOrderItemRepository orderItemRepository;
    @Mock private LabOrderRepository orderRepository;
    @Mock private PatientChargeRepository chargeRepository;
    @Mock private AuthorizationService authorizationService;
    @Mock private AuditService auditService;
    @Mock private JdbcTemplate jdbc;

    @InjectMocks private LabOrderBillingService service;

    private LabOrderItem item(UUID orderItemId, UUID orderId) {
        LabOrderItem item = new LabOrderItem();
        item.setId(orderItemId);
        item.setLabOrderId(orderId);
        item.setLabTestMasterId(UUID.randomUUID());
        return item;
    }

    private LabOrder order(UUID orderId, UUID organizationId) {
        LabOrder order = new LabOrder();
        order.setId(orderId);
        order.setOrganizationId(organizationId);
        order.setPatientId(UUID.randomUUID());
        order.setBranchId(UUID.randomUUID());
        order.setOrderedAt(Instant.now());
        return order;
    }

    @Test void createChargeIsIdempotentForExistingCharge() {
        UUID orderItemId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        when(orderItemRepository.findById(orderItemId)).thenReturn(Optional.of(item(orderItemId, orderId)));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order(orderId, organizationId)));
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        when(chargeRepository.findByLaboratoryOrderItemId(orderItemId)).thenReturn(new PatientCharge());

        PatientCharge result = service.createCharge(orderItemId);

        assertThat(result).isNotNull();
    }

    @Test void createChargeRejectsWhenNoPriceSnapshot() {
        UUID orderItemId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        LabOrderItem noPrice = item(orderItemId, orderId);
        noPrice.setPriceSnapshot(null);
        when(orderItemRepository.findById(orderItemId)).thenReturn(Optional.of(noPrice));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order(orderId, organizationId)));
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        when(chargeRepository.findByLaboratoryOrderItemId(orderItemId)).thenReturn(null);

        assertThatThrownBy(() -> service.createCharge(orderItemId))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(ex -> assertThat(((BusinessValidationException) ex).getCode()).isEqualTo("LAB_PRICING_PENDING"));
    }
}
