package com.hms.modules.radiology;

import com.hms.modules.radiology.policy.RadiologyOrderStatusTransitionPolicy;

import org.junit.jupiter.api.Test;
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
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.InvalidStateTransitionException;
import com.hms.modules.doctor.dto.response.DoctorBookingOptionResponse;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
import com.hms.security.AuthorizationService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.radiology.dto.request.RadiologyOrderRequest;
import com.hms.modules.radiology.dto.response.RadiologyOrderResponse;
import com.hms.modules.radiology.entity.RadiologyOrder;
import com.hms.modules.radiology.entity.RadiologyProcedure;
import com.hms.modules.radiology.repository.RadiologyOrderRepository;
import com.hms.modules.radiology.repository.RadiologyProcedureRepository;
import com.hms.modules.radiology.service.RadiologyOrderService;
import com.hms.modules.radiology.service.RadiologyBillingService;
import com.hms.modules.patientbilling.service.PatientCancellationAdjustmentService;
@ExtendWith(MockitoExtension.class)
class RadiologyOrderServiceTest {

    @Mock
    private RadiologyOrderRepository repository;

    @Mock
    private RadiologyProcedureRepository procedureRepository;

    @Mock
    private RadiologyOrderStatusTransitionPolicy transitionPolicy;

    @Mock
    private NumberingService numberingService;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private DoctorProfileRepository doctorProfileRepository;

    @Mock
    private AuditService auditService;

    @Mock
    private RadiologyBillingService billingService;

    @Mock
    private PatientCancellationAdjustmentService cancellationAdjustments;

    @InjectMocks
    private RadiologyOrderService service;

    @Test
    void createBuildsOrderWithAccessionNumbering() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID procedureId = UUID.randomUUID();
        UUID orderedBy = UUID.randomUUID();
        UUID orderingDoctorUserId = UUID.randomUUID();
        LocalDateTime displayedBookingAt = LocalDateTime.of(2026, 12, 21, 21, 16);

        RadiologyProcedure procedure = new RadiologyProcedure();
        procedure.setId(procedureId);
        procedure.setOrganizationId(organizationId);
        procedure.setStatus("ACTIVE");

        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(doctorProfileRepository.findBookingOptions(organizationId, branchId, null))
                .thenReturn(List.of(new DoctorBookingOptionResponse(
                        orderedBy, orderingDoctorUserId, "Ordering", null, "Doctor", null, 15)));
        when(procedureRepository.findForUpdate(procedureId)).thenReturn(Optional.of(procedure));
        when(numberingService.next("RADIOLOGY_ORDER", organizationId, branchId, "RAD-"))
                .thenReturn("RAD-000001");
        when(repository.save(any(RadiologyOrder.class))).thenAnswer(invocation -> {
            RadiologyOrder saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });
        when(billingService.billingStatus(any())).thenReturn("ISSUED");

        RadiologyOrderRequest request = new RadiologyOrderRequest(
                patientId, null, null, procedureId, orderingDoctorUserId, "ROUTINE", "chest pain",
                displayedBookingAt);
        RadiologyOrderResponse response = service.create(request);

        assertThat(response.accessionNumber()).isEqualTo("RAD-000001");
        assertThat(response.status()).isEqualTo("ORDERED");
        assertThat(response.patientId()).isEqualTo(patientId);
        assertThat(response.orderedBy()).isEqualTo(orderedBy);
        assertThat(response.billingStatus()).isEqualTo("ISSUED");
        assertThat(response.displayedBookingAt()).isEqualTo(displayedBookingAt);
        verify(authorizationService).requireAnyPermission("RADIOLOGY_ORDER_CREATE", "PATIENT_BILL_CREATE");
        verify(billingService).validateOrderRequest(patientId, null, null, procedureId);
        verify(billingService).billOrderAfterCreation(any());
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createLeavesOrderingDoctorUnsetForReceptionistWithoutDoctorSelection() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID procedureId = UUID.randomUUID();
        UUID receptionistId = UUID.randomUUID();
        RadiologyProcedure procedure = new RadiologyProcedure();
        procedure.setId(procedureId);
        procedure.setOrganizationId(organizationId);
        procedure.setStatus("ACTIVE");

        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(authorizationService.currentUserId()).thenReturn(receptionistId);
        when(doctorProfileRepository.findBookingOptions(organizationId, branchId, null)).thenReturn(List.of());
        when(procedureRepository.findForUpdate(procedureId)).thenReturn(Optional.of(procedure));
        when(numberingService.next("RADIOLOGY_ORDER", organizationId, branchId, "RAD-"))
                .thenReturn("RAD-000002");
        when(repository.save(any(RadiologyOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(billingService.billingStatus(any())).thenReturn("ISSUED");
        when(billingService.billOrderAfterCreation(any())).thenReturn(null);

        service.create(new RadiologyOrderRequest(
                UUID.randomUUID(), null, null, procedureId, null, null, null,
                LocalDateTime.of(2026, 12, 24, 20, 0)));

        org.mockito.ArgumentCaptor<RadiologyOrder> savedOrder =
                org.mockito.ArgumentCaptor.forClass(RadiologyOrder.class);
        verify(repository).save(savedOrder.capture());
        assertThat(savedOrder.getValue().getOrderedBy()).isNull();
    }

    @Test
    void createRejectsOrderingDoctorOutsideActiveBranchOptions() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID procedureId = UUID.randomUUID();
        UUID requestedDoctorId = UUID.randomUUID();
        RadiologyProcedure procedure = new RadiologyProcedure();
        procedure.setId(procedureId);
        procedure.setOrganizationId(organizationId);
        procedure.setStatus("ACTIVE");

        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(doctorProfileRepository.findBookingOptions(organizationId, branchId, null)).thenReturn(List.of());
        when(procedureRepository.findForUpdate(procedureId)).thenReturn(Optional.of(procedure));

        assertThatThrownBy(() -> service.create(new RadiologyOrderRequest(
                UUID.randomUUID(), null, null, procedureId, requestedDoctorId, null, null,
                LocalDateTime.of(2026, 12, 24, 20, 0))))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                .hasMessageContaining("active in the current branch");
        verify(repository, org.mockito.Mockito.never()).save(any(RadiologyOrder.class));
    }

    @Test
    void createRequiresOrderCreatePermission() {
        UUID procedureId = UUID.randomUUID();
        RadiologyProcedure procedure = new RadiologyProcedure();
        procedure.setId(procedureId);
        procedure.setOrganizationId(UUID.randomUUID());
        doThrow(new com.hms.common.exception.AuthorizationException(
                "ACCESS_DENIED", "Missing required permission: PATIENT_BILL_CREATE"))
                .when(authorizationService)
                .requireAnyPermission("RADIOLOGY_ORDER_CREATE", "PATIENT_BILL_CREATE");

        RadiologyOrderRequest request = new RadiologyOrderRequest(
                UUID.randomUUID(), null, null, procedureId, null, null, null,
                LocalDateTime.of(2026, 12, 21, 21, 16));

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
    }

    @Test
    void createRejectsUnpricedProcedureBeforeSavingOrder() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID procedureId = UUID.randomUUID();
        RadiologyProcedure procedure = new RadiologyProcedure();
        procedure.setId(procedureId);
        procedure.setOrganizationId(organizationId);
        procedure.setStatus("ACTIVE");
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(procedureRepository.findForUpdate(procedureId)).thenReturn(Optional.of(procedure));
        doThrow(new com.hms.common.exception.BusinessValidationException(
                "RADIOLOGY_PRICING_PENDING", "No effective radiology price is available"))
                .when(billingService)
                .validateOrderRequest(any(), any(), any(), eq(procedureId));

        RadiologyOrderRequest request = new RadiologyOrderRequest(
                UUID.randomUUID(), null, null, procedureId, null, null, null,
                LocalDateTime.of(2026, 12, 21, 21, 16));

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                .hasMessageContaining("price");
        verify(repository, org.mockito.Mockito.never()).save(any(RadiologyOrder.class));
    }

    @Test
    void listRequiresBranchContextAndSearches() {
        UUID branchId = UUID.randomUUID();
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.search(any(), any(), any(), eq(branchId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(null, null, "ORDERED", 0, 20);

        verify(repository).search(isNull(), isNull(), eq("ORDERED"), eq(branchId), any(Pageable.class));
    }

    @Test
    void advanceStatusAppliesValidTransition() {
        UUID organizationId = UUID.randomUUID();
        RadiologyOrder order = new RadiologyOrder();
        order.setId(UUID.randomUUID());
        order.setOrganizationId(organizationId);
        order.setStatus("SCHEDULED");
        when(repository.findById(order.getId())).thenReturn(Optional.of(order));
        authenticateBranch(organizationId, null);
        when(repository.save(any(RadiologyOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RadiologyOrderResponse response = service.advanceStatus(order.getId(), "IN_PROGRESS");

        assertThat(response.status()).isEqualTo("IN_PROGRESS");
    }

    @Test
    void invalidTransitionIsRejected() {
        UUID organizationId = UUID.randomUUID();
        RadiologyOrder order = new RadiologyOrder();
        order.setId(UUID.randomUUID());
        order.setOrganizationId(organizationId);
        order.setStatus("ORDERED");
        when(repository.findById(order.getId())).thenReturn(Optional.of(order));
        authenticateBranch(organizationId, null);
        doThrow(new InvalidStateTransitionException("Invalid radiology order status transition"))
                .when(transitionPolicy).validate(eq("ORDERED"), eq("REPORTED"));

        assertThatThrownBy(() -> service.advanceStatus(order.getId(), "REPORTED"))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void requireOrderRejectsForeignOrganization() {
        UUID id = UUID.randomUUID();
        RadiologyOrder order = new RadiologyOrder();
        order.setId(id);
        order.setOrganizationId(UUID.randomUUID());
        when(repository.findById(id)).thenReturn(Optional.of(order));
        doThrow(new com.hms.common.exception.AuthorizationException(
                "ORGANIZATION_ACCESS_DENIED", "Resource belongs to a different organization"))
                .when(authorizationService).requireOrganizationMatch(order.getOrganizationId());

        assertThatThrownBy(() -> service.requireOrder(id))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
    }

    @Test
    void requireOrderThrowsWhenMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.requireOrder(id))
                .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
    }

    @Test
    void getReturnsResponse() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        RadiologyOrder order = new RadiologyOrder();
        order.setId(UUID.randomUUID());
        order.setOrganizationId(organizationId);
        order.setBranchId(branchId);
        order.setPatientId(UUID.randomUUID());
        order.setStatus("ORDERED");
        when(repository.findById(order.getId())).thenReturn(Optional.of(order));
        when(authorizationService.currentUser()).thenReturn(
                new com.hms.security.AuthenticatedUser(
                        UUID.randomUUID(), organizationId, branchId, Set.of(), Set.of(), 0));

        RadiologyOrderResponse response = service.get(order.getId());

        assertThat(response.status()).isEqualTo("ORDERED");
        assertThat(response.patientId()).isEqualTo(order.getPatientId());
    }

    @Test
    void advanceStatusRejectsOrderFromAnotherBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID assignedBranch = UUID.randomUUID();
        RadiologyOrder order = new RadiologyOrder();
        order.setId(UUID.randomUUID());
        order.setOrganizationId(organizationId);
        order.setBranchId(UUID.randomUUID());
        order.setStatus("SCHEDULED");
        when(repository.findById(order.getId())).thenReturn(Optional.of(order));
        authenticateBranch(organizationId, assignedBranch);

        assertThatThrownBy(() -> service.advanceStatus(order.getId(), "IN_PROGRESS"))
                .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
        verify(repository, org.mockito.Mockito.never()).save(any(RadiologyOrder.class));
    }

    @Test
    void cancelCreatesCreditAndPreservesCancellationReason() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        RadiologyOrder order = new RadiologyOrder();
        order.setId(orderId);
        order.setOrganizationId(organizationId);
        order.setBranchId(branchId);
        order.setPatientId(patientId);
        order.setStatus("SCHEDULED");
        when(repository.findForUpdate(orderId)).thenReturn(Optional.of(order));
        when(repository.save(any(RadiologyOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(billingService.chargeIdForOrder(orderId)).thenReturn(List.of(UUID.randomUUID()));
        when(billingService.billingStatus(orderId)).thenReturn("CANCELLED");
        authenticateBranch(organizationId, branchId);
        when(authorizationService.currentUserId()).thenReturn(UUID.randomUUID());

        RadiologyOrderResponse response = service.cancel(orderId, "Patient declined");

        assertThat(response.status()).isEqualTo("CANCELLED");
        verify(cancellationAdjustments).creditCancelledClinicalCharges(
                eq("RADIOLOGY"), eq(orderId), eq(organizationId), eq(branchId), eq(patientId),
                any(), eq("Patient declined"));
        verify(transitionPolicy).validate("SCHEDULED", "CANCELLED");
    }

    @Test
    void organizationWideUserCanAccessOrderAcrossBranches() {
        UUID organizationId = UUID.randomUUID();
        RadiologyOrder order = new RadiologyOrder();
        order.setId(UUID.randomUUID());
        order.setOrganizationId(organizationId);
        order.setBranchId(UUID.randomUUID());
        when(repository.findById(order.getId())).thenReturn(Optional.of(order));
        authenticateBranch(organizationId, null);

        assertThat(service.requireOrder(order.getId())).isSameAs(order);
    }

    private void authenticateBranch(UUID organizationId, UUID branchId) {
        when(authorizationService.currentUser()).thenReturn(
                new com.hms.security.AuthenticatedUser(
                        UUID.randomUUID(), organizationId, branchId, Set.of(), Set.of(), 0));
    }
}