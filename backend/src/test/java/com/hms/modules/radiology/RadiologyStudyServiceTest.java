package com.hms.modules.radiology;

import com.hms.modules.radiology.policy.RadiologyStudyStatusTransitionPolicy;

import com.hms.modules.radiology.dto.request.RadiologyScheduleRequest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.InvalidStateTransitionException;
import com.hms.security.AuthorizationService;
import com.hms.modules.radiology.dto.response.RadiologyStudyResponse;
import com.hms.modules.radiology.entity.RadiologyModality;
import com.hms.modules.radiology.entity.RadiologyOrder;
import com.hms.modules.radiology.entity.RadiologyStudy;
import com.hms.modules.radiology.repository.RadiologyModalityRepository;
import com.hms.modules.radiology.repository.RadiologyStudyRepository;
import com.hms.modules.radiology.service.RadiologyOrderService;
import com.hms.modules.radiology.service.RadiologyStudyService;
@ExtendWith(MockitoExtension.class)
class RadiologyStudyServiceTest {

    @Mock
    private RadiologyStudyRepository repository;

    @Mock
    private RadiologyModalityRepository modalityRepository;

    @Mock
    private RadiologyStudyStatusTransitionPolicy transitionPolicy;

    @Mock
    private RadiologyOrderService orderService;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private RadiologyStudyService service;

    @Test
    void studyLookupRequiresPacsViewPermission() {
        doThrow(new AuthorizationException("ACCESS_DENIED", "Missing permission"))
                .when(authorizationService).requirePermission("PACS_VIEW");

        assertThatThrownBy(() -> service.get(UUID.randomUUID()))
                .isInstanceOf(AuthorizationException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void scheduleCreatesStudyAndAdvancesOrder() {
        UUID organizationId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID modalityId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();

        RadiologyOrder order = new RadiologyOrder();
        order.setId(orderId);
        order.setOrganizationId(organizationId);
        order.setPatientId(patientId);
        order.setStatus("ORDERED");
        when(orderService.requireOrder(orderId)).thenReturn(order);

        RadiologyModality modality = new RadiologyModality();
        modality.setId(modalityId);
        modality.setOrganizationId(organizationId);
        when(modalityRepository.findById(modalityId)).thenReturn(Optional.of(modality));
        when(repository.save(any(RadiologyStudy.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RadiologyScheduleRequest request = new RadiologyScheduleRequest(modalityId, null);
        RadiologyStudyResponse response = service.schedule(orderId, request);

        assertThat(response.status()).isEqualTo("SCHEDULED");
        assertThat(response.radiologyOrderId()).isEqualTo(orderId);
        assertThat(response.modalityId()).isEqualTo(modalityId);
        verify(orderService).advanceStatus(orderId, "SCHEDULED");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void scheduleRejectsOrderNotInOrderedState() {
        UUID organizationId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        RadiologyOrder order = new RadiologyOrder();
        order.setId(orderId);
        order.setOrganizationId(organizationId);
        order.setStatus("SCHEDULED");
        when(orderService.requireOrder(orderId)).thenReturn(order);

        RadiologyScheduleRequest request = new RadiologyScheduleRequest(UUID.randomUUID(), null);

        assertThatThrownBy(() -> service.schedule(orderId, request))
                .isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any(RadiologyStudy.class));
    }

    @Test
    void startAdvancesStudyToInProgressAndOrder() {
        UUID organizationId = UUID.randomUUID();
        UUID studyId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID technicianId = UUID.randomUUID();

        RadiologyStudy study = new RadiologyStudy();
        study.setId(studyId);
        study.setRadiologyOrderId(orderId);
        study.setStatus("SCHEDULED");
        RadiologyStudy stored = new RadiologyStudy();
        stored.setId(studyId);
        stored.setRadiologyOrderId(orderId);
        stored.setStatus("IN_PROGRESS");
        stored.setTechnicianUserId(technicianId);

        RadiologyOrder order = new RadiologyOrder();
        order.setId(orderId);
        order.setOrganizationId(organizationId);
        order.setPatientId(UUID.randomUUID());
        order.setStatus("SCHEDULED");

        when(repository.findById(studyId)).thenReturn(Optional.of(study));
        when(orderService.requireOrder(any(UUID.class))).thenReturn(order);
        when(authorizationService.currentUserId()).thenReturn(technicianId);
        when(repository.save(any(RadiologyStudy.class))).thenAnswer(invocation -> {
            RadiologyStudy saved = invocation.getArgument(0);
            saved.setId(studyId);
            return saved;
        });

        RadiologyStudyResponse response = service.start(studyId);

        assertThat(response.status()).isEqualTo("IN_PROGRESS");
        assertThat(response.technicianUserId()).isEqualTo(technicianId);
        verify(orderService).advanceStatus(orderId, "IN_PROGRESS");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void startRejectsInvalidStudyTransition() {
        UUID studyId = UUID.randomUUID();
        RadiologyStudy study = new RadiologyStudy();
        study.setId(studyId);
        study.setRadiologyOrderId(UUID.randomUUID());
        study.setStatus("COMPLETED");
        when(repository.findById(studyId)).thenReturn(Optional.of(study));
        doThrow(new InvalidStateTransitionException("Invalid radiology study status transition"))
                .when(transitionPolicy).validate(eq("COMPLETED"), eq("IN_PROGRESS"));

        assertThatThrownBy(() -> service.start(studyId))
                .isInstanceOf(InvalidStateTransitionException.class);
        verify(repository, never()).save(any(RadiologyStudy.class));
    }

    @Test
    void completeAdvancesStudyToCompletedAndOrder() {
        UUID organizationId = UUID.randomUUID();
        UUID studyId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID admissionId = UUID.randomUUID();

        RadiologyStudy study = new RadiologyStudy();
        study.setId(studyId);
        study.setRadiologyOrderId(orderId);
        study.setStatus("IN_PROGRESS");

        RadiologyOrder order = new RadiologyOrder();
        order.setId(orderId);
        order.setOrganizationId(organizationId);
        order.setPatientId(admissionId);
        order.setStatus("IN_PROGRESS");

        when(repository.findById(studyId)).thenReturn(Optional.of(study));
        when(orderService.requireOrder(any(UUID.class))).thenReturn(order);
        when(repository.save(any(RadiologyStudy.class))).thenAnswer(invocation -> {
            RadiologyStudy saved = invocation.getArgument(0);
            saved.setId(studyId);
            return saved;
        });

        RadiologyStudyResponse response = service.complete(studyId);

        assertThat(response.status()).isEqualTo("COMPLETED");
        assertThat(response.completedAt()).isNotNull();
        verify(orderService).advanceStatus(orderId, "COMPLETED");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void listSearchesUnderBranchContext() {
        UUID branchId = UUID.randomUUID();
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.search(any(), any(), eq(branchId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(null, "COMPLETED", 0, 20);

        verify(repository).search(any(), eq("COMPLETED"), eq(branchId), any(Pageable.class));
    }

    @Test
    void requireStudyThrowsWhenMissing() {
        UUID studyId = UUID.randomUUID();
        when(repository.findById(studyId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.requireStudy(studyId))
                .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
    }

    @Test
    void requireStudyPropagatesOrderBranchRejection() {
        UUID studyId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        RadiologyStudy study = new RadiologyStudy();
        study.setId(studyId);
        study.setRadiologyOrderId(orderId);
        when(repository.findById(studyId)).thenReturn(Optional.of(study));
        when(orderService.requireOrder(orderId)).thenThrow(
                new com.hms.common.exception.ResourceNotFoundException(
                        "RADIOLOGY_ORDER_NOT_FOUND", "Radiology order not found"));

        assertThatThrownBy(() -> service.requireStudy(studyId))
                .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
        verify(orderService).requireOrder(orderId);
    }

    @Test
    void startRejectsMissingStudy() {
        UUID studyId = UUID.randomUUID();
        when(repository.findById(studyId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.start(studyId))
                .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
    }
}