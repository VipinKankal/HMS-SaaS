package com.hms.modules.clinical;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.clinical.dto.request.ClinicalNoteRequest;
import com.hms.modules.clinical.dto.response.ClinicalNoteResponse;
import com.hms.modules.clinical.entity.ClinicalNote;
import com.hms.modules.clinical.repository.ClinicalNoteRepository;
import com.hms.modules.clinical.repository.ConsultationRepository;
import com.hms.modules.clinical.service.ClinicalNoteService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.InvalidStateTransitionException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.opd.entity.OpdVisit;
import com.hms.modules.opd.repository.OpdVisitRepository;
@ExtendWith(MockitoExtension.class)
class ClinicalNoteServiceTest {
    @Mock com.hms.modules.staff.service.StaffClinicalCredentialPolicy credentialPolicy;
    @Mock ClinicalNoteRepository repository;
    @Mock OpdVisitRepository visits;
    @Mock ConsultationRepository consultations;
    @Mock AuthorizationService authorization;
    @Mock AuditService audit;
    @InjectMocks ClinicalNoteService service;
    UUID visitId = UUID.randomUUID();
    UUID organizationId = UUID.randomUUID();
    UUID branchId = UUID.randomUUID();
    UUID patientId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    OpdVisit visit;

    @BeforeEach void setup() {
        visit = mock(OpdVisit.class);
    }

    void accessibleVisit() {
        when(visits.findById(visitId)).thenReturn(Optional.of(visit));
        when(visit.getOrganizationId()).thenReturn(organizationId);
        when(visit.getBranchId()).thenReturn(branchId);
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(authorization.requireBranchId()).thenReturn(branchId);
    }

    void saveWorks() {
        when(repository.save(any())).thenAnswer(invocation -> {
            ClinicalNote note = invocation.getArgument(0);
            if (note.getId() == null) note.setId(UUID.randomUUID());
            return note;
        });
    }

    ClinicalNote note(String status) {
        ClinicalNote note = new ClinicalNote();
        note.setId(UUID.randomUUID());
        note.setOpdVisitId(visitId);
        note.setPatientId(patientId);
        note.setContent("Original content");
        note.setStatus(status);
        note.setVersionNumber(1);
        when(repository.findForUpdate(note.getId())).thenReturn(Optional.of(note));
        return note;
    }

    @Test void visitCreationPersistsTrustedPatientVisitAuthorAndDraft() {
        accessibleVisit();
        when(visit.getId()).thenReturn(visitId);
        when(visit.getPatientId()).thenReturn(patientId);
        when(authorization.currentUserId()).thenReturn(userId);
        saveWorks();
        ClinicalNoteResponse result = service.createByVisit(visitId,
                new ClinicalNoteRequest(UUID.randomUUID(), "Progress", "Content", null));
        assertThat(result.id()).isNotNull();
        assertThat(result.opdVisitId()).isEqualTo(visitId);
        assertThat(result.patientId()).isEqualTo(patientId);
        assertThat(result.authorUserId()).isEqualTo(userId);
        assertThat(result.status()).isEqualTo("DRAFT");
        verify(audit).record(any());
    }

    @Test void crossOrganizationIsHiddenAndNeverSaved() {
        when(visits.findById(visitId)).thenReturn(Optional.of(visit));
        when(visit.getOrganizationId()).thenReturn(UUID.randomUUID());
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        assertThatThrownBy(() -> service.createByVisit(visitId,
                new ClinicalNoteRequest(null, null, "Content", null)))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(repository, audit);
    }

    @Test void crossBranchIsHidden() {
        accessibleVisit();
        when(visit.getBranchId()).thenReturn(UUID.randomUUID());
        assertThatThrownBy(() -> service.listByVisit(visitId)).isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(repository);
    }

    @Test void missingPermissionPreventsEvenResourceLookup() {
        doThrow(new AuthorizationException("ACCESS_DENIED", "Denied"))
                .when(authorization).requirePermission("CONSULTATION_CREATE");
        assertThatThrownBy(() -> service.createByVisit(visitId,
                new ClinicalNoteRequest(null, null, "Content", null))).isInstanceOf(AuthorizationException.class);
        verifyNoInteractions(visits, repository, audit);
    }

    @Test void finalizedContentCannotBeOverwritten() {
        accessibleVisit();
        ClinicalNote original = note("FINAL");
        assertThatThrownBy(() -> service.update(original.getId(),
                new ClinicalNoteRequest(null, null, "Replacement", "DRAFT")))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThat(original.getContent()).isEqualTo("Original content");
        verify(repository, never()).save(any());
    }

    @Test void draftCannotJumpLifecycleThroughUpdate() {
        accessibleVisit();
        ClinicalNote original = note("DRAFT");
        assertThatThrownBy(() -> service.update(original.getId(),
                new ClinicalNoteRequest(null, null, "Replacement", "FINAL")))
                .isInstanceOf(InvalidStateTransitionException.class);
        verify(repository, never()).save(any());
    }

    @Test void amendmentCreatesNewVersionAndPreservesOriginalContentAndFinalization() {
        accessibleVisit();
        ClinicalNote original = note("FINAL");
        Instant finalized = Instant.parse("2026-10-01T00:00:00Z");
        original.setFinalizedAt(finalized);
        when(authorization.currentUserId()).thenReturn(userId);
        saveWorks();
        ClinicalNoteResponse correction = service.amend(original.getId());
        assertThat(correction.id()).isNotEqualTo(original.getId());
        assertThat(correction.versionNumber()).isEqualTo(2);
        assertThat(correction.status()).isEqualTo("DRAFT");
        assertThat(original.getStatus()).isEqualTo("AMENDED");
        assertThat(original.getContent()).isEqualTo("Original content");
        assertThat(original.getFinalizedAt()).isEqualTo(finalized);
        verify(repository).save(argThat(n -> original.getId().equals(n.getPreviousNoteId())));
        verify(audit).record(any());
    }

    @Test void draftCannotBeAmendedAndFinalCannotBeFinalizedAgain() {
        accessibleVisit();
        ClinicalNote original = note("DRAFT");
        assertThatThrownBy(() -> service.amend(original.getId())).isInstanceOf(InvalidStateTransitionException.class);
        original.setStatus("FINAL");
        assertThatThrownBy(() -> service.finalize(original.getId())).isInstanceOf(InvalidStateTransitionException.class);
        verify(repository, never()).save(any());
    }
}
