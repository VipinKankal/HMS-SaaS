package com.hms.modules.clinical.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.clinical.dto.request.ClinicalNoteRequest;
import com.hms.modules.clinical.dto.response.ClinicalNoteResponse;
import com.hms.modules.clinical.entity.ClinicalNote;
import com.hms.modules.clinical.entity.Consultation;
import com.hms.modules.clinical.mapper.ClinicalNoteMapper;
import com.hms.modules.clinical.repository.ClinicalNoteRepository;
import com.hms.modules.clinical.repository.ConsultationRepository;
import com.hms.common.exception.InvalidStateTransitionException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.opd.entity.OpdVisit;
import com.hms.modules.opd.repository.OpdVisitRepository;
@Service
public class ClinicalNoteService {

    private static final String NOT_FOUND_CODE = "CLINICAL_NOTE_NOT_FOUND";

    private final ClinicalNoteRepository repository;
    private final OpdVisitRepository visits;
    private final ConsultationRepository consultations;
    private final AuthorizationService authorization;
    private final AuditService audit;
    private final com.hms.modules.staff.service.StaffClinicalCredentialPolicy credentialPolicy;

    public ClinicalNoteService(ClinicalNoteRepository repository, OpdVisitRepository visits,
                               ConsultationRepository consultations, AuthorizationService authorization, AuditService audit,
                               com.hms.modules.staff.service.StaffClinicalCredentialPolicy credentialPolicy) {
        this.repository = repository;
        this.visits = visits;
        this.consultations = consultations;
        this.authorization = authorization;
        this.audit = audit;
        this.credentialPolicy = credentialPolicy;
    }

    @Transactional(readOnly = true)
    public List<ClinicalNoteResponse> listByConsultation(UUID consultationId) {
        authorization.requirePermission("OPD_VIEW");
        requireConsultationVisit(consultationId);
        return repository.findByConsultationId(consultationId).stream()
                .map(ClinicalNoteMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ClinicalNoteResponse> listByVisit(UUID opdVisitId) {
        authorization.requirePermission("OPD_VIEW");
        requireVisit(opdVisitId);
        return repository.findByOpdVisitId(opdVisitId).stream()
                .map(ClinicalNoteMapper::toResponse)
                .toList();
    }

    @Transactional
    public ClinicalNoteResponse create(UUID consultationId, ClinicalNoteRequest request) {
        authorization.requirePermission("CONSULTATION_CREATE");
        OpdVisit visit = requireConsultationVisit(consultationId);
        return persistDraft(visit, consultationId, request);
    }

    @Transactional
    public ClinicalNoteResponse createByVisit(UUID visitId, ClinicalNoteRequest request) {
        authorization.requirePermission("CONSULTATION_CREATE");
        return persistDraft(requireVisit(visitId), null, request);
    }

    private ClinicalNoteResponse persistDraft(OpdVisit visit, UUID consultationId, ClinicalNoteRequest request) {
        validateDraftRequest(request);
        ClinicalNote entity = new ClinicalNote();
        entity.setConsultationId(consultationId);
        entity.setOpdVisitId(visit.getId());
        entity.setPatientId(visit.getPatientId());
        ClinicalNoteMapper.apply(entity, request);
        entity.setAuthorUserId(authorization.currentUserId());
        Instant now = Instant.now();
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus("DRAFT");
        }
        if (entity.getVersionNumber() == null) {
            entity.setVersionNumber(1);
        }
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return saveAndAudit(entity, "CLINICAL_NOTE_CREATED");
    }

    @Transactional
    public ClinicalNoteResponse update(UUID id, ClinicalNoteRequest request) {
        authorization.requirePermission("CONSULTATION_CREATE");
        ClinicalNote entity = require(id);
        requireDraft(entity);
        validateDraftRequest(request);
        ClinicalNoteMapper.apply(entity, request);
        entity.setStatus("DRAFT");
        entity.setAuthorUserId(authorization.currentUserId());
        entity.setUpdatedAt(Instant.now());
        return saveAndAudit(entity, "CLINICAL_NOTE_UPDATED");
    }

    @Transactional
    public ClinicalNoteResponse finalize(UUID id) {
        authorization.requirePermission("CONSULTATION_COMPLETE");
        credentialPolicy.requireVerified(authorization.currentUserId());
        ClinicalNote entity = require(id);
        requireDraft(entity);
        Instant now = Instant.now();
        entity.setStatus("FINAL");
        entity.setFinalizedAt(now);
        entity.setUpdatedAt(now);
        return saveAndAudit(entity, "CLINICAL_NOTE_FINALIZED");
    }

    @Transactional
    public ClinicalNoteResponse amend(UUID id) {
        authorization.requirePermission("CONSULTATION_AMEND");
        ClinicalNote entity = require(id);
        if (!"FINAL".equals(entity.getStatus())) {
            throw new InvalidStateTransitionException("Only a finalized clinical note can be amended");
        }
        Instant now = Instant.now();
        // Keep the original content and finalization time intact. The correction
        // is a new editable version, linked to the historical finalized note.
        ClinicalNote correction = new ClinicalNote();
        correction.setPreviousNoteId(entity.getId());
        correction.setPatientId(entity.getPatientId());
        correction.setOpdVisitId(entity.getOpdVisitId());
        correction.setConsultationId(entity.getConsultationId());
        correction.setAuthorUserId(authorization.currentUserId());
        correction.setNoteType(entity.getNoteType());
        correction.setContent(entity.getContent());
        correction.setVersionNumber(entity.getVersionNumber() == null ? 2 : entity.getVersionNumber() + 1);
        correction.setStatus("DRAFT");
        correction.setCreatedAt(now);
        correction.setUpdatedAt(now);
        entity.setStatus("AMENDED");
        entity.setUpdatedAt(now);
        repository.save(entity);
        return saveAndAudit(correction, "CLINICAL_NOTE_AMENDED");
    }

    private ClinicalNoteResponse saveAndAudit(ClinicalNote note, String action) {
        ClinicalNoteResponse saved = ClinicalNoteMapper.toResponse(repository.save(note));
        audit.record(AuditService.AuditEntry.of("CLINICAL", action, "CLINICAL_NOTE", saved.id())
                .withPatient(saved.patientId()).withSnapshot(null, saved));
        return saved;
    }

    private ClinicalNote require(UUID id) {
        ClinicalNote note = repository.findForUpdate(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Clinical note not found"));
        requireVisit(note.getOpdVisitId());
        return note;
    }

    private OpdVisit requireConsultationVisit(UUID consultationId) {
        Consultation consultation = consultations.findById(consultationId).orElseThrow(() ->
                new ResourceNotFoundException("CONSULTATION_NOT_FOUND", "Consultation not found"));
        return requireVisit(consultation.getOpdVisitId());
    }

    private OpdVisit requireVisit(UUID visitId) {
        if (visitId == null) {
            throw new ResourceNotFoundException("OPD_VISIT_NOT_FOUND", "OPD visit not found");
        }
        OpdVisit visit = visits.findById(visitId).orElseThrow(() ->
                new ResourceNotFoundException("OPD_VISIT_NOT_FOUND", "OPD visit not found"));
        if (!authorization.requireOrganizationId().equals(visit.getOrganizationId())
                || !authorization.requireBranchId().equals(visit.getBranchId())) {
            throw new ResourceNotFoundException("OPD_VISIT_NOT_FOUND", "OPD visit not found");
        }
        return visit;
    }

    private static void requireDraft(ClinicalNote note) {
        if (!"DRAFT".equals(note.getStatus())) {
            throw new InvalidStateTransitionException("Finalized clinical notes cannot be overwritten");
        }
    }

    private static void validateDraftRequest(ClinicalNoteRequest request) {
        if (request.status() != null && !"DRAFT".equals(request.status())) {
            throw new InvalidStateTransitionException("Clinical note status is managed by lifecycle operations");
        }
    }
}
