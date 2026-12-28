package com.hms.modules.patient.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.patient.dto.request.PatientIdentifierRequest;
import com.hms.modules.patient.dto.response.PatientIdentifierResponse;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.entity.PatientIdentifier;
import com.hms.modules.patient.mapper.PatientIdentifierMapper;
import com.hms.modules.patient.repository.PatientIdentifierRepository;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.common.idempotency.IdempotencyService;

@Service
public class PatientIdentifierService {

    private static final String PATIENT_NOT_FOUND_CODE = "PATIENT_NOT_FOUND";
    private static final String NOT_FOUND_CODE = "PATIENT_IDENTIFIER_NOT_FOUND";
    private static final String AUDIT_MODULE = "PATIENT";
    private static final String AUDIT_ENTITY_TYPE = "PatientIdentifier";

    private final PatientIdentifierRepository repository;
    private final PatientRepository patientRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final IdempotencyService idempotencyService;

    public PatientIdentifierService(PatientIdentifierRepository repository,
            PatientRepository patientRepository,
            AuthorizationService authorizationService,
            AuditService auditService,
            IdempotencyService idempotencyService) {
        this.repository = repository;
        this.patientRepository = patientRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.idempotencyService = idempotencyService;
    }

    @Transactional
    public PageResponse<PatientIdentifierResponse> list(UUID patientId, int page, int size) {
        return list(patientId, page, size, false);
    }

    @Transactional
    public PageResponse<PatientIdentifierResponse> list(UUID patientId, int page, int size, boolean reveal) {
        authorizationService.requirePermission("PATIENT_IDENTIFIER_VIEW");
        Patient patient = requirePatient(patientId);
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "identifierType"));
        Page<PatientIdentifier> results = repository.findByPatientId(patientId, pageable);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, reveal ? "PATIENT_IDENTIFIER_REVEAL" : "PATIENT_IDENTIFIER_VIEW",
                AUDIT_ENTITY_TYPE, null).withPatient(patient.getId()));
        return PageResponse.from(results, identifier -> PatientIdentifierMapper.toResponse(identifier, reveal));
    }

    @Transactional
    public PatientIdentifierResponse create(UUID patientId, PatientIdentifierRequest request) {
        return create(patientId, request, null);
    }

    @Transactional
    public PatientIdentifierResponse create(UUID patientId, PatientIdentifierRequest request, String idempotencyKey) {
        if (idempotencyKey == null) {
            authorizationService.requirePermission("PATIENT_IDENTIFIER_CREATE");
            return createAuthorized(patientId, request);
        }
        return idempotencyService.executeWithAuthorization(
                idempotencyKey, "PATIENT_IDENTIFIER_CREATE:" + patientId, request,
                PatientIdentifierResponse.class,
                () -> authorizationService.requirePermission("PATIENT_IDENTIFIER_CREATE"),
                () -> createAuthorized(patientId, request));
    }

    private PatientIdentifierResponse createAuthorized(UUID patientId, PatientIdentifierRequest request) {
        Patient patient = requirePatient(patientId);
        PatientIdentifier entity = new PatientIdentifier();
        PatientIdentifierMapper.apply(entity, request);
        entity.setPatientId(patient.getId());
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        PatientIdentifier saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_IDENTIFIER_CREATE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(patient.getId()));
        return PatientIdentifierMapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID patientId, UUID identifierId) {
        authorizationService.requirePermission("PATIENT_IDENTIFIER_UPDATE");
        Patient patient = requirePatient(patientId);
        PatientIdentifier entity = repository.findByIdAndPatientId(identifierId, patient.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        NOT_FOUND_CODE, "Patient identifier not found"));
        repository.delete(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_IDENTIFIER_DELETE", AUDIT_ENTITY_TYPE, entity.getId())
                .withPatient(patient.getId()));
    }

    private Patient requirePatient(UUID patientId) {
        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException(PATIENT_NOT_FOUND_CODE, "Patient not found"));
        authorizationService.requireOrganizationMatch(patient.getOrganizationId());
        if (authorizationService.hasRole("RECEPTIONIST")
                && !authorizationService.requireBranchId().equals(patient.getBranchId())) {
            throw new ResourceNotFoundException(PATIENT_NOT_FOUND_CODE, "Patient not found");
        }
        return patient;
    }
}
