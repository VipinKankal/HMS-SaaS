package com.hms.modules.laboratory;

import com.hms.modules.laboratory.policy.LabOrderStatusTransitionPolicy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.test.util.ReflectionTestUtils;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.InvalidStateTransitionException;
import com.hms.security.AuthorizationService;
import com.hms.security.AuthenticatedUser;
import com.hms.modules.laboratory.dto.request.LabOrderItemRequest;
import com.hms.modules.laboratory.dto.request.LabOrderRequest;
import com.hms.modules.laboratory.dto.response.LabOrderResponse;
import com.hms.modules.laboratory.entity.LabOrder;
import com.hms.modules.laboratory.entity.LabTestMaster;
import com.hms.modules.laboratory.repository.LabOrderItemRepository;
import com.hms.modules.laboratory.repository.LabOrderRepository;
import com.hms.modules.laboratory.repository.LabTestMasterRepository;
import com.hms.modules.laboratory.service.LabOrderService;
import com.hms.modules.pricing.service.LaboratoryPricing;
import com.hms.modules.opd.service.NumberingService;
@ExtendWith(MockitoExtension.class)
class LabOrderServiceTest {

    @Mock
    private LabOrderRepository repository;

    @Mock
    private LabOrderItemRepository itemRepository;

    @Mock
    private LabTestMasterRepository testMasterRepository;

    @Mock
    private NumberingService numberingService;

    @Mock
    private LabOrderStatusTransitionPolicy transitionPolicy;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @Mock
    private LaboratoryPricing laboratoryPricing;

    @InjectMocks
    private LabOrderService service;

    @BeforeEach
    void injectLaboratoryPricing() {
        ReflectionTestUtils.setField(service, "laboratoryPricing", laboratoryPricing);
    }

    @Test
    void createBuildsOrderWithNumberingAndSnapshotItems() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID testMasterId = UUID.randomUUID();
        UUID orderedBy = UUID.randomUUID();

        LabTestMaster test = new LabTestMaster();
        test.setId(testMasterId);
        test.setOrganizationId(organizationId);
        test.setCode("CBC");
        test.setName("Complete Blood Count");
        test.setStatus("ACTIVE");

        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(numberingService.next("LAB_ORDER", organizationId, branchId, "LAB-"))
                .thenReturn("LAB-000001");
        when(repository.save(any(LabOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(testMasterRepository.findForUpdate(testMasterId)).thenReturn(Optional.of(test));
        when(itemRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        when(itemRepository.findByLabOrderId(any())).thenReturn(List.of());

        LabOrderRequest request = new LabOrderRequest(patientId, null, null, orderedBy,
                "ROUTINE", "clinical notes", List.of(new LabOrderItemRequest(testMasterId, "STAT")));
        LabOrderResponse response = service.create(request);

        assertThat(response.orderNumber()).isEqualTo("LAB-000001");
        assertThat(response.status()).isEqualTo("ORDERED");
        assertThat(response.patientId()).isEqualTo(patientId);
        verify(itemRepository).saveAll(anyList());
    }

    @Test
    void listRequiresBranchContextAndSearches() {
        UUID branchId = UUID.randomUUID();
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.search(any(), any(), eq(branchId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(null, "ORDERED", 0, 20);

        verify(repository).search(isNull(), eq("ORDERED"), eq(branchId), any(Pageable.class));
    }

    @Test
    void reportedOrderCannotBeChanged() {
        UUID organizationId = UUID.randomUUID();
        LabOrder order = new LabOrder();
        order.setId(UUID.randomUUID());
        order.setOrganizationId(organizationId);
        order.setStatus("REPORTED");
        when(repository.findById(order.getId())).thenReturn(Optional.of(order));
        authenticateBranch(organizationId, null);

        assertThatThrownBy(() -> service.updateStatus(order.getId(), "IN_PROGRESS"))
                .isInstanceOf(com.hms.common.exception.ConflictException.class);
    }

    @Test
    void invalidTransitionIsRejected() {
        UUID organizationId = UUID.randomUUID();
        LabOrder order = new LabOrder();
        order.setId(UUID.randomUUID());
        order.setOrganizationId(organizationId);
        order.setStatus("ORDERED");
        when(repository.findById(order.getId())).thenReturn(Optional.of(order));
        authenticateBranch(organizationId, null);
        doThrow(new InvalidStateTransitionException("Invalid lab order status transition"))
                .when(transitionPolicy).validate(eq("ORDERED"), eq("REPORTED"));

        assertThatThrownBy(() -> service.updateStatus(order.getId(), "REPORTED"))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void updateStatusAppliesValidTransition() {
        UUID organizationId = UUID.randomUUID();
        LabOrder order = new LabOrder();
        order.setId(UUID.randomUUID());
        order.setOrganizationId(organizationId);
        order.setStatus("IN_PROGRESS");
        when(repository.findById(order.getId())).thenReturn(Optional.of(order));
        authenticateBranch(organizationId, null);
        when(repository.save(any(LabOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(itemRepository.findByLabOrderId(any())).thenReturn(List.of());

        LabOrderResponse response = service.updateStatus(order.getId(), "REPORTED");

        assertThat(response.status()).isEqualTo("REPORTED");
    }

    @Test
    void updateStatusRejectsOrderFromAnotherBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID assignedBranch = UUID.randomUUID();
        LabOrder order = new LabOrder();
        order.setId(UUID.randomUUID());
        order.setOrganizationId(organizationId);
        order.setBranchId(UUID.randomUUID());
        order.setStatus("ORDERED");
        when(repository.findById(order.getId())).thenReturn(Optional.of(order));
        authenticateBranch(organizationId, assignedBranch);

        assertThatThrownBy(() -> service.updateStatus(order.getId(), "IN_PROGRESS"))
                .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
        verify(repository, org.mockito.Mockito.never()).save(any(LabOrder.class));
    }

    @Test
    void organizationWideUserCanAccessOrderAcrossBranches() {
        UUID organizationId = UUID.randomUUID();
        LabOrder order = new LabOrder();
        order.setId(UUID.randomUUID());
        order.setOrganizationId(organizationId);
        order.setBranchId(UUID.randomUUID());
        when(repository.findById(order.getId())).thenReturn(Optional.of(order));
        authenticateBranch(organizationId, null);

        assertThat(service.requireOrder(order.getId())).isSameAs(order);
    }

    private void authenticateBranch(UUID organizationId, UUID branchId) {
        when(authorizationService.currentUser()).thenReturn(new AuthenticatedUser(
                UUID.randomUUID(), organizationId, branchId, Set.of(), Set.of(), 0));
    }
}
