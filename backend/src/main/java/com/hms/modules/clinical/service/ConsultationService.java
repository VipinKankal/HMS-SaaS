package com.hms.modules.clinical.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hms.modules.clinical.dto.request.ConsultationRequest;
import com.hms.modules.clinical.dto.response.ConsultationResponse;
import com.hms.modules.clinical.entity.Consultation;
import com.hms.modules.clinical.mapper.ConsultationMapper;
import com.hms.modules.clinical.repository.ConsultationRepository;
import com.hms.common.exception.ResourceNotFoundException;
@Service
public class ConsultationService {

    private static final String NOT_FOUND_CODE = "CONSULTATION_NOT_FOUND";

    private final ConsultationRepository repository;
    private final ClinicalAccessService access;
    private final com.hms.modules.metering.service.VisitMeteringService meteringService;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    public ConsultationService(ConsultationRepository repository, ClinicalAccessService access,
                               com.hms.modules.metering.service.VisitMeteringService meteringService,
                               org.springframework.jdbc.core.JdbcTemplate jdbc) {
        this.repository = repository;
        this.access = access;
        this.meteringService = meteringService;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public List<ConsultationResponse> listByVisit(UUID opdVisitId) {
        access.requireVisit(opdVisitId, "OPD_VIEW");
        return repository.findByOpdVisitId(opdVisitId).stream()
                .map(ConsultationMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ConsultationResponse get(UUID id) {
        Consultation entity = require(id);
        access.requireVisit(entity.getOpdVisitId(), "OPD_VIEW");
        return ConsultationMapper.toResponse(entity);
    }

    @Transactional
    public ConsultationResponse create(UUID opdVisitId, ConsultationRequest request) {
        var visit = access.requireVisit(opdVisitId, "CONSULTATION_CREATE");
        validateDraftRequest(request);
        Consultation entity = new Consultation();
        entity.setOpdVisitId(opdVisitId);
        ConsultationMapper.apply(entity, request);
        entity.setDoctorId(visit.getDoctorId());
        Instant now = Instant.now();
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus("DRAFT");
        }
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        Consultation saved = repository.save(entity);
        access.audit("CONSULTATION_CREATED", "Consultation", saved.getId(), visit.getPatientId(), null, ConsultationMapper.toResponse(saved));
        return ConsultationMapper.toResponse(saved);
    }

    @Transactional
    public ConsultationResponse update(UUID id, ConsultationRequest request) {
        Consultation entity = requireLocked(id);
        var visit = access.requireVisit(entity.getOpdVisitId(), "CONSULTATION_CREATE");
        access.requireDraft(entity.getStatus());
        validateDraftRequest(request);
        var before = ConsultationMapper.toResponse(entity);
        ConsultationMapper.apply(entity, request);
        entity.setDoctorId(visit.getDoctorId());
        entity.setStatus("DRAFT");
        entity.setUpdatedAt(Instant.now());
        access.audit("CONSULTATION_UPDATED", "Consultation", id, visit.getPatientId(), before, ConsultationMapper.toResponse(entity));
        return ConsultationMapper.toResponse(repository.save(entity));
    }

    @Transactional
    public ConsultationResponse complete(UUID id) {
        Consultation entity = requireLocked(id);
        var visit = access.requireVisit(entity.getOpdVisitId(), "CONSULTATION_COMPLETE");
        access.requireDraft(entity.getStatus());
        Instant now = Instant.now();
        entity.setStatus("COMPLETED");
        entity.setCompletedAt(now);
        var appointmentSnapshot=jdbc.queryForList("""
                select a.follow_up_validity_days_snapshot from opd_visits v
                left join appointments a on a.id=v.appointment_id where v.id=?
                """,entity.getOpdVisitId());
        Integer validityDays=appointmentSnapshot.isEmpty() || appointmentSnapshot.getFirst().get("follow_up_validity_days_snapshot")==null
                ?7:((Number)appointmentSnapshot.getFirst().get("follow_up_validity_days_snapshot")).intValue();
        entity.setAppliedFollowUpValidityDays(validityDays);
        entity.setFollowUpEligibleUntil(now.atZone(java.time.ZoneId.of("Asia/Kolkata")).toLocalDate().plusDays(validityDays));
        entity.setUpdatedAt(now);
        Consultation saved = repository.save(entity);
        // Visit metering: idempotent +1 per completed independent consultation.
        // Amendment corrections (previousConsultationId != null) are not metered.
        meteringService.meterConsultation(saved.getId());
        access.audit("CONSULTATION_COMPLETED", "Consultation", id, visit.getPatientId(), null, ConsultationMapper.toResponse(saved));
        return ConsultationMapper.toResponse(saved);
    }

    @Transactional
    public ConsultationResponse amend(UUID id) {
        Consultation entity = requireLocked(id);
        var visit = access.requireVisit(entity.getOpdVisitId(), "CONSULTATION_AMEND");
        if (!"COMPLETED".equals(entity.getStatus())) throw new com.hms.common.exception.InvalidStateTransitionException("Only completed consultations can be amended");
        var original = ConsultationMapper.toResponse(entity);
        Instant now = Instant.now();
        entity.setStatus("AMENDED");
        entity.setAmendedAt(now);
        entity.setUpdatedAt(now);
        repository.save(entity);
        Consultation correction = new Consultation();
        org.springframework.beans.BeanUtils.copyProperties(entity, correction, "id", "completedAt", "amendedAt", "createdAt", "updatedAt");
        correction.setStatus("DRAFT");
        correction.setPreviousConsultationId(entity.getId());
        correction.setCreatedAt(now);
        correction.setUpdatedAt(now);
        Consultation saved = repository.save(correction);
        access.audit("CONSULTATION_AMENDED", "Consultation", id, visit.getPatientId(), original, ConsultationMapper.toResponse(saved));
        return ConsultationMapper.toResponse(saved);
    }

    private Consultation require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Consultation not found"));
    }

    private Consultation requireLocked(UUID id) {
        return repository.findForUpdate(id).orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Consultation not found"));
    }

    private void validateDraftRequest(ConsultationRequest request) {
        if (request.status() != null && !request.status().isBlank() && !"DRAFT".equals(request.status()))
            throw new com.hms.common.exception.BusinessValidationException("CONSULTATION_STATUS_INVALID", "Use lifecycle endpoints to change consultation status");
    }
}
