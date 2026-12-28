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
import com.hms.modules.patient.dto.request.PatientContactRequest;
import com.hms.modules.patient.dto.response.PatientContactResponse;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.entity.PatientContact;
import com.hms.modules.patient.mapper.PatientContactMapper;
import com.hms.modules.patient.repository.PatientContactRepository;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.common.idempotency.IdempotencyService;

@Service
public class PatientContactService {

    private static final String PATIENT_NOT_FOUND_CODE = "PATIENT_NOT_FOUND";
    private static final String NOT_FOUND_CODE = "PATIENT_CONTACT_NOT_FOUND";
    private static final String AUDIT_MODULE = "PATIENT";
    private static final String AUDIT_ENTITY_TYPE = "PatientContact";

    private final PatientContactRepository repository;
    private final PatientRepository patientRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final IdempotencyService idempotencyService;

    public PatientContactService(PatientContactRepository repository,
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

    @Transactional(readOnly = true)
    public PageResponse<PatientContactResponse> list(UUID patientId, int page, int size) {
        authorizationService.requirePermission("PATIENT_VIEW");
        requirePatient(patientId);
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "contactType"));
        Page<PatientContact> results = repository.findByPatientId(patientId, pageable);
        return PageResponse.from(results, PatientContactMapper::toResponse);
    }

    @Transactional
    public PatientContactResponse create(UUID patientId, PatientContactRequest request) {
        return create(patientId, request, null);
    }

    @Transactional
    public PatientContactResponse create(UUID patientId, PatientContactRequest request, String idempotencyKey) {
        if (idempotencyKey == null) {
            authorizationService.requirePermission("PATIENT_CREATE");
            return createAuthorized(patientId, request);
        }
        return idempotencyService.executeWithAuthorization(
                idempotencyKey, "PATIENT_CONTACT_CREATE:" + patientId, request,
                PatientContactResponse.class,
                () -> authorizationService.requirePermission("PATIENT_CREATE"),
                () -> createAuthorized(patientId, request));
    }

    private PatientContactResponse createAuthorized(UUID patientId, PatientContactRequest request) {
        Patient patient = requirePatient(patientId);
        PatientContact entity = new PatientContact();
        PatientContactMapper.apply(entity, request);
        entity.setPatientId(patient.getId());
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        PatientContact saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_CONTACT_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return PatientContactMapper.toResponse(saved);
    }

    @Transactional
    public PatientContactResponse update(UUID patientId, UUID contactId, PatientContactRequest request) {
        authorizationService.requirePermission("PATIENT_UPDATE");
        Patient patient = requirePatient(patientId);
        PatientContact entity = requireContact(patient.getId(), contactId);
        PatientContactMapper.apply(entity, request);
        entity.setUpdatedAt(Instant.now());
        PatientContact saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_CONTACT_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return PatientContactMapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID patientId, UUID contactId) {
        authorizationService.requirePermission("PATIENT_UPDATE");
        Patient patient = requirePatient(patientId);
        PatientContact entity = requireContact(patient.getId(), contactId);
        repository.delete(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_CONTACT_DELETE", AUDIT_ENTITY_TYPE, entity.getId()));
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

    private PatientContact requireContact(UUID patientId, UUID contactId) {
        return repository.findByIdAndPatientId(contactId, patientId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Patient contact not found"));
    }
}
