package com.hms.modules.laboratory;

import com.hms.modules.laboratory.policy.LabOrderStatusTransitionPolicy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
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
import com.hms.modules.laboratory.entity.LabOrderItem;
import com.hms.modules.laboratory.entity.LabTestMaster;
import com.hms.modules.laboratory.repository.LabOrderItemRepository;
import com.hms.modules.laboratory.repository.LabOrderRepository;
import com.hms.modules.laboratory.repository.LabTestMasterRepository;
import com.hms.modules.doctor.dto.response.DoctorBookingOptionResponse;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
import com.hms.modules.doctor.service.DoctorPortalService;
import com.hms.modules.laboratory.service.LabOrderService;
import com.hms.modules.laboratory.service.LabOrderBillingService;
import com.hms.modules.patientbilling.service.PatientCancellationAdjustmentService;
import com.hms.modules.pricing.service.LaboratoryPricing;
import com.hms.modules.opd.service.NumberingService;
@ExtendWith(MockitoExtension.class)
class LabOrderServiceTest {

    @Mock
    private LabOrderRepository repository;

    @Mock
    private DoctorProfileRepository doctorProfileRepository;

    @Mock
    private DoctorPortalService doctorPortalService;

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

    @Mock
    private LabOrderBillingService billingService;

    @Mock
    private PatientCancellationAdjustmentService cancellationAdjustments;

    @InjectMocks
    private LabOrderService service;

    @BeforeEach
    void injectLaboratoryPricing() {
        ReflectionTestUtils.setField(service, "laboratoryPricing", laboratoryPricing);
    }

    @Test
    void doctorClinicalViewUsesAssignedPatientAccessForLabResults() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        LabOrder order = new LabOrder();
        order.setId(orderId);
        order.setOrganizationId(organizationId);
        order.setBranchId(branchId);
        order.setPatientId(patientId);
        when(authorizationService.hasPermission("LAB_RESULT_VIEW")).thenReturn(false);
        when(authorizationService.currentUser()).thenReturn(new AuthenticatedUser(
                userId, organizationId, branchId, Set.of("DOCTOR"),
                Set.of("DOCTOR_CLINICAL_RECORD_VIEW"), 0));
        when(repository.findById(orderId)).thenReturn(Optional.of(order));

        assertThat(service.requireResultViewOrder(orderId)).isSameAs(order);

        verify(doctorPortalService).recordDiagnosticView(patientId, null, orderId, "PATHOLOGY");
    }

    @Test
    void doctorClinicalViewCannotReadLabOrderFromAnotherBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID orderBranchId = UUID.randomUUID();
        UUID currentBranchId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        LabOrder order = new LabOrder();
        order.setId(orderId);
        order.setOrganizationId(organizationId);
        order.setBranchId(orderBranchId);
        when(authorizationService.hasPermission("LAB_RESULT_VIEW")).thenReturn(false);
        when(authorizationService.currentUser()).thenReturn(new AuthenticatedUser(
                UUID.randomUUID(), organizationId, currentBranchId, Set.of("DOCTOR"),
                Set.of("DOCTOR_CLINICAL_RECORD_VIEW"), 0));
        when(repository.findById(orderId)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.requireResultViewOrder(orderId))
                .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);

        verify(doctorPortalService, never()).recordDiagnosticView(any(), any(), any(), any());
    }

    @Test
    void createBuildsOrderWithNumberingAndSnapshotItems() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID testMasterId = UUID.randomUUID();
        UUID orderedBy = UUID.randomUUID();
        UUID orderedByUser = UUID.randomUUID();
        LocalDateTime displayedBookingAt = LocalDateTime.of(2026, 12, 21, 21, 7);

        LabTestMaster test = new LabTestMaster();
        test.setId(testMasterId);
        test.setOrganizationId(organizationId);
        test.setCode("CBC");
        test.setName("Complete Blood Count");
        test.setStatus("ACTIVE");

        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(doctorProfileRepository.findBookingOptions(organizationId, branchId, null))
                .thenReturn(List.of(new DoctorBookingOptionResponse(
                        orderedBy, orderedByUser, "Doctor", null, "Test", null, 20)));
        when(numberingService.next("LAB_ORDER", organizationId, branchId, "LAB-"))
                .thenReturn("LAB-000001");
        when(repository.save(any(LabOrder.class))).thenAnswer(invocation -> {
            LabOrder saved = invocation.getArgument(0);
            if (saved.getId() == null) saved.setId(UUID.randomUUID());
            return saved;
        });
        when(testMasterRepository.findForUpdate(testMasterId)).thenReturn(Optional.of(test));
        when(laboratoryPricing.resolve(eq(organizationId), eq(testMasterId), eq(branchId), any(Instant.class)))
                .thenReturn(new LaboratoryPricing.Effective(
                        UUID.randomUUID(), new BigDecimal("125.5000"), branchId, Instant.now()));
        when(itemRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        when(itemRepository.findByLabOrderId(any())).thenReturn(List.of());

        LabOrderRequest request = new LabOrderRequest(patientId, null, null, orderedByUser,
                "ROUTINE", "clinical notes", List.of(new LabOrderItemRequest(testMasterId, "STAT")),
                displayedBookingAt);
        LabOrderResponse response = service.create(request);

        assertThat(response.orderNumber()).isEqualTo("LAB-000001");
        assertThat(response.status()).isEqualTo("ORDERED");
        assertThat(response.patientId()).isEqualTo(patientId);
        assertThat(response.orderedBy()).isEqualTo(orderedBy);
        assertThat(response.orderedByDoctorName()).isEqualTo("Dr. Doctor Test");
        assertThat(response.workflowStatus()).isEqualTo("BOOKED");
        assertThat(response.tokenNumber()).isEqualTo("LAB-000001");
        assertThat(response.billingStatus()).isEqualTo("PENDING_BILLING");
        assertThat(response.displayedBookingAt()).isEqualTo(displayedBookingAt);
        verify(itemRepository).saveAll(anyList());
        verify(billingService).validateOrderAssociation(patientId, null, null);
        verify(billingService).billOrderAfterCreation(any());
    }

    @Test
    void createLeavesOrderingDoctorUnsetForReceptionistWithoutDoctorSelection() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID testMasterId = UUID.randomUUID();
        UUID receptionistId = UUID.randomUUID();
        LabTestMaster test = new LabTestMaster();
        test.setId(testMasterId);
        test.setOrganizationId(organizationId);
        test.setCode("CBC");
        test.setName("Complete Blood Count");
        test.setStatus("ACTIVE");

        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(authorizationService.currentUserId()).thenReturn(receptionistId);
        when(doctorProfileRepository.findBookingOptions(organizationId, branchId, null))
                .thenReturn(List.of());
        when(numberingService.next("LAB_ORDER", organizationId, branchId, "LAB-"))
                .thenReturn("LAB-000002");
        when(testMasterRepository.findForUpdate(testMasterId)).thenReturn(Optional.of(test));
        when(laboratoryPricing.resolve(eq(organizationId), eq(testMasterId), eq(branchId), any(Instant.class)))
                .thenReturn(new LaboratoryPricing.Effective(
                        UUID.randomUUID(), new BigDecimal("125.5000"), branchId, Instant.now()));
        when(repository.save(any(LabOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(itemRepository.findByLabOrderId(any())).thenReturn(List.of());

        LabOrderRequest request = new LabOrderRequest(
                patientId, null, null, null, "ROUTINE", null,
                List.of(new LabOrderItemRequest(testMasterId, "ROUTINE")),
                LocalDateTime.of(2026, 12, 24, 20, 0));

        service.create(request);

        ArgumentCaptor<LabOrder> savedOrder = ArgumentCaptor.forClass(LabOrder.class);
        verify(repository).save(savedOrder.capture());
        assertThat(savedOrder.getValue().getOrderedBy()).isNull();
    }

    @Test
    void createRejectsOrderingDoctorOutsideActiveBranchOptions() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(doctorProfileRepository.findBookingOptions(organizationId, branchId, null))
                .thenReturn(List.of());

        LabOrderRequest request = new LabOrderRequest(
                UUID.randomUUID(), null, null, UUID.randomUUID(), "ROUTINE", null,
                List.of(new LabOrderItemRequest(UUID.randomUUID(), "ROUTINE")),
                LocalDateTime.of(2026, 12, 24, 20, 0));

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                .hasMessageContaining("active in the current branch");
        verify(repository, never()).save(any(LabOrder.class));
    }

    @Test
    void createRejectsMissingPriceBeforeSavingOrder() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID testMasterId = UUID.randomUUID();
        LabTestMaster test = new LabTestMaster();
        test.setId(testMasterId);
        test.setOrganizationId(organizationId);
        test.setCode("CBC");
        test.setName("Complete Blood Count");
        test.setStatus("ACTIVE");

        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(testMasterRepository.findForUpdate(testMasterId)).thenReturn(Optional.of(test));
        when(laboratoryPricing.resolve(eq(organizationId), eq(testMasterId), eq(branchId), any(Instant.class)))
                .thenReturn(null);

        LabOrderRequest request = new LabOrderRequest(
                patientId, null, null, null, null, null, List.of(new LabOrderItemRequest(testMasterId, null)),
                LocalDateTime.of(2026, 12, 21, 21, 7));

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                .hasMessageContaining("price");
        verify(repository, org.mockito.Mockito.never()).save(any(LabOrder.class));
    }

    @Test
    void createRejectsPatientOutsideAuthorizedBranchBeforeSavingOrder() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        doThrow(new com.hms.common.exception.ResourceNotFoundException(
                "PATIENT_NOT_FOUND", "Patient not found"))
                .when(billingService).validateOrderAssociation(patientId, null, null);

        LabOrderRequest request = new LabOrderRequest(
                patientId, null, null, null, null, null,
                List.of(new LabOrderItemRequest(UUID.randomUUID(), null)),
                LocalDateTime.of(2026, 12, 21, 21, 7));

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
        verify(repository, org.mockito.Mockito.never()).save(any(LabOrder.class));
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
    void listAndGetRequireLabOrderOrResultViewPermission() {
        doThrow(new com.hms.common.exception.AuthorizationException("ACCESS_DENIED", "Missing permission"))
                .when(authorizationService).requireAnyPermission("LAB_ORDER_VIEW", "LAB_RESULT_VIEW");

        assertThatThrownBy(() -> service.list(null, null, 0, 20))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        assertThatThrownBy(() -> service.get(UUID.randomUUID()))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);

        verify(repository, never()).search(any(), any(), any(), any());
        verify(repository, never()).findById(any());
    }

    @Test
    void doctorOrderResponseOmitsPricingFields() throws Exception {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        LabOrder order = new LabOrder();
        order.setId(orderId);
        order.setOrganizationId(organizationId);
        order.setBranchId(branchId);
        LabOrderItem item = new LabOrderItem();
        item.setId(UUID.randomUUID());
        item.setPriceSnapshot(new BigDecimal("125.00"));
        item.setPricingVersionId(UUID.randomUUID());
        when(repository.findById(orderId)).thenReturn(Optional.of(order));
        when(itemRepository.findByLabOrderId(orderId)).thenReturn(List.of(item));
        when(authorizationService.hasRole("DOCTOR")).thenReturn(true);
        authenticateBranch(organizationId, branchId);

        LabOrderResponse response = service.get(orderId);

        assertThat(response.items().get(0).priceSnapshot()).isNull();
        assertThat(response.items().get(0).pricingVersionId()).isNull();
        String json = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(response);
        assertThat(json).doesNotContain("priceSnapshot", "pricingVersionId");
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
    void markReportedAdvancesOrderOnlyOnce() {
        UUID organizationId = UUID.randomUUID();
        LabOrder order = new LabOrder();
        order.setId(UUID.randomUUID());
        order.setOrganizationId(organizationId);
        order.setStatus("ORDERED");
        when(repository.findById(order.getId())).thenReturn(Optional.of(order));
        when(repository.save(any(LabOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));
        authenticateBranch(organizationId, null);

        service.markReported(order.getId());
        service.markReported(order.getId());

        assertThat(order.getStatus()).isEqualTo("REPORTED");
        verify(transitionPolicy).validate("ORDERED", "REPORTED");
        verify(repository).save(order);
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void markReportedKeepsCancelledOrderClosed() {
        UUID organizationId = UUID.randomUUID();
        LabOrder order = new LabOrder();
        order.setId(UUID.randomUUID());
        order.setOrganizationId(organizationId);
        order.setStatus("CANCELLED");
        when(repository.findById(order.getId())).thenReturn(Optional.of(order));
        authenticateBranch(organizationId, null);

        service.markReported(order.getId());

        verify(repository, never()).save(any(LabOrder.class));
        verify(transitionPolicy, never()).validate(any(), any());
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
    void cancelRequiresReasonAndCreatesCreditBeforeChangingOrderStatus() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        UUID chargeId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        LabOrder order = new LabOrder();
        order.setId(orderId);
        order.setOrganizationId(organizationId);
        order.setBranchId(branchId);
        order.setPatientId(patientId);
        order.setStatus("IN_PROGRESS");
        LabOrderItem item = new LabOrderItem();
        item.setId(itemId);
        item.setLabOrderId(orderId);
        item.setStatus("PENDING");
        when(repository.findForUpdate(orderId)).thenReturn(Optional.of(order));
        when(repository.save(any(LabOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(itemRepository.findByLabOrderId(orderId)).thenReturn(List.of(item));
        when(billingService.chargeIdForItem(itemId)).thenReturn(chargeId);
        authenticateBranch(organizationId, branchId);
        when(authorizationService.currentUserId()).thenReturn(UUID.randomUUID());

        LabOrderResponse response = service.cancel(orderId, "Ordered in error");

        assertThat(response.status()).isEqualTo("CANCELLED");
        assertThat(item.getStatus()).isEqualTo("CANCELLED");
        verify(cancellationAdjustments).creditCancelledClinicalCharges(
                "LAB", orderId, organizationId, branchId, patientId, List.of(chargeId), "Ordered in error");
        verify(transitionPolicy).validate("IN_PROGRESS", "CANCELLED");
    }

    @Test
    void cancelIsIdempotentForAlreadyCancelledOrder() {
        UUID organizationId = UUID.randomUUID();
        LabOrder order = new LabOrder();
        order.setId(UUID.randomUUID());
        order.setOrganizationId(organizationId);
        order.setStatus("CANCELLED");
        when(repository.findForUpdate(order.getId())).thenReturn(Optional.of(order));
        when(itemRepository.findByLabOrderId(order.getId())).thenReturn(List.of());
        authenticateBranch(organizationId, null);

        service.cancel(order.getId(), "Retry");

        verify(cancellationAdjustments, org.mockito.Mockito.never())
                .creditCancelledClinicalCharges(any(), any(), any(), any(), any(), any(), any());
        verify(repository, org.mockito.Mockito.never()).save(any(LabOrder.class));
    }

    @Test
    void cancelRejectsAnOrderAfterSampleCollection() {
        UUID organizationId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        LabOrder order = new LabOrder();
        order.setId(orderId);
        order.setOrganizationId(organizationId);
        order.setStatus("ORDERED");
        when(repository.findForUpdate(orderId)).thenReturn(Optional.of(order));
        when(itemRepository.findByLabOrderId(orderId)).thenReturn(List.of());
        when(billingService.hasCollectedSample(orderId)).thenReturn(true);
        authenticateBranch(organizationId, null);

        assertThatThrownBy(() -> service.cancel(orderId, "No longer needed"))
                .isInstanceOf(com.hms.common.exception.ConflictException.class)
                .hasMessageContaining("sample");
        verify(cancellationAdjustments, org.mockito.Mockito.never())
                .creditCancelledClinicalCharges(any(), any(), any(), any(), any(), any(), any());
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
