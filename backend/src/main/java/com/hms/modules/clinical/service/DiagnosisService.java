package com.hms.modules.clinical.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hms.modules.clinical.dto.request.DiagnosisRequest;
import com.hms.modules.clinical.dto.response.DiagnosisResponse;
import com.hms.modules.clinical.entity.Diagnosis;
import com.hms.modules.clinical.entity.DiagnosisMaster;
import com.hms.modules.clinical.mapper.DiagnosisMapper;
import com.hms.modules.clinical.repository.DiagnosisMasterRepository;
import com.hms.modules.clinical.repository.DiagnosisRepository;
import com.hms.common.exception.ResourceNotFoundException;
@Service
public class DiagnosisService {

    private static final String NOT_FOUND_CODE = "DIAGNOSIS_NOT_FOUND";

    private final DiagnosisRepository repository;
    private final ClinicalAccessService access;
    private final DiagnosisMasterRepository masters;

    public DiagnosisService(DiagnosisRepository repository, ClinicalAccessService access, DiagnosisMasterRepository masters) {
        this.repository = repository;
        this.access = access;
        this.masters = masters;
    }

    @Transactional(readOnly = true)
    public List<DiagnosisResponse> listByVisit(UUID opdVisitId) {
        access.requireVisit(opdVisitId, "OPD_VIEW");
        return repository.findByOpdVisitId(opdVisitId).stream()
                .map(DiagnosisMapper::toResponse)
                .toList();
    }

    @Transactional
    public DiagnosisResponse create(UUID opdVisitId, DiagnosisRequest request) {
        var visit = access.requireVisit(opdVisitId, "CONSULTATION_CREATE");
        Diagnosis entity = new Diagnosis();
        entity.setOpdVisitId(opdVisitId);
        DiagnosisMapper.apply(entity, request);
        entity.setPatientId(visit.getPatientId());
        entity.setDiagnosedBy(access.userId());
        applySnapshot(entity, request);
        Instant now = Instant.now();
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus("ACTIVE");
        }
        entity.setDiagnosedAt(now);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        Diagnosis saved = repository.save(entity);
        access.audit("DIAGNOSIS_CREATED", "Diagnosis", saved.getId(), saved.getPatientId(), null, DiagnosisMapper.toResponse(saved));
        return DiagnosisMapper.toResponse(saved);
    }

    @Transactional
    public DiagnosisResponse update(UUID id, DiagnosisRequest request) {
        Diagnosis entity = require(id);
        access.requireVisit(entity.getOpdVisitId(), "CONSULTATION_AMEND");
        var before = DiagnosisMapper.toResponse(entity);
        DiagnosisMapper.apply(entity, request);
        applySnapshot(entity, request);
        entity.setUpdatedAt(Instant.now());
        access.audit("DIAGNOSIS_AMENDED", "Diagnosis", id, entity.getPatientId(), before, DiagnosisMapper.toResponse(entity));
        return DiagnosisMapper.toResponse(repository.save(entity));
    }

    @Transactional
    public void delete(UUID id) {
        Diagnosis entity = require(id);
        access.requireVisit(entity.getOpdVisitId(), "CONSULTATION_AMEND");
        var before = DiagnosisMapper.toResponse(entity);
        entity.setStatus("INACTIVE");
        entity.setUpdatedAt(Instant.now());
        repository.save(entity);
        access.audit("DIAGNOSIS_INACTIVATED", "Diagnosis", id, entity.getPatientId(), before, DiagnosisMapper.toResponse(entity));
    }

    private Diagnosis require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Diagnosis not found"));
    }

    private void applySnapshot(Diagnosis entity, DiagnosisRequest request) {
        if (request.diagnosisMasterId() != null) {
            DiagnosisMaster master = masters.findById(request.diagnosisMasterId())
                    .filter(m -> "ACTIVE".equals(m.getStatus()))
                    .orElseThrow(() -> new ResourceNotFoundException("DIAGNOSIS_MASTER_NOT_FOUND", "Diagnosis not found"));
            entity.setCodeSnapshot(master.getCode());
            entity.setNameSnapshot(master.getName());
        } else if (request.nameSnapshot() == null || request.nameSnapshot().isBlank()) {
            throw new com.hms.common.exception.BusinessValidationException("DIAGNOSIS_NAME_REQUIRED", "Diagnosis name is required");
        }
    }
}
