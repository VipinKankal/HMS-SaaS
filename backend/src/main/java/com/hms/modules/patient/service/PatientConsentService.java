package com.hms.modules.patient.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.patient.dto.request.PatientConsentRequest;
import com.hms.modules.patient.dto.response.PatientConsentResponse;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.entity.PatientConsent;
import com.hms.modules.patient.mapper.PatientConsentMapper;
import com.hms.modules.patient.repository.PatientConsentRepository;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.common.idempotency.IdempotencyService;

@Service
public class PatientConsentService {

    public static final String STATUS_GRANTED = "GRANTED";
    public static final String STATUS_REVOKED = "REVOKED";

    private static final String PATIENT_NOT_FOUND_CODE = "PATIENT_NOT_FOUND";
    private static final String NOT_FOUND_CODE = "PATIENT_CONSENT_NOT_FOUND";
    private static final String ALREADY_REVOKED_CODE = "CONSENT_ALREADY_REVOKED";
    private static final String AUDIT_MODULE = "PATIENT";
    private static final String AUDIT_ENTITY_TYPE = "PatientConsent";

    private final PatientConsentRepository repository;
    private final PatientRepository patientRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final IdempotencyService idempotencyService;

    public PatientConsentService(PatientConsentRepository repository,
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
    public PageResponse<PatientConsentResponse> list(UUID patientId, int page, int size) {
        authorizationService.requirePermission("PATIENT_VIEW");
        requirePatient(patientId);
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "consentedAt"));
        Page<PatientConsent> results = repository.findByPatientId(patientId, pageable);
        return PageResponse.from(results, PatientConsentMapper::toResponse);
    }

    @Transactional
    public PatientConsentResponse create(UUID patientId, PatientConsentRequest request) {
        return create(patientId, request, null);
    }

    @Transactional
    public PatientConsentResponse create(UUID patientId, PatientConsentRequest request, String idempotencyKey) {
        if (idempotencyKey == null) {
            authorizationService.requirePermission("PATIENT_CREATE");
            return createAuthorized(patientId, request);
        }
        return idempotencyService.executeWithAuthorization(
                idempotencyKey, "PATIENT_CONSENT_CREATE:" + patientId, request,
                PatientConsentResponse.class,
                () -> authorizationService.requirePermission("PATIENT_CREATE"),
                () -> createAuthorized(patientId, request));
    }

    private PatientConsentResponse createAuthorized(UUID patientId, PatientConsentRequest request) {
        Patient patient = requirePatient(patientId);
        PatientConsent entity = new PatientConsent();
        PatientConsentMapper.apply(entity, request);
        entity.setPatientId(patient.getId());
        entity.setStatus(STATUS_GRANTED);
        entity.setCapturedBy(authorizationService.currentUserId());
        Instant now = Instant.now();
        entity.setConsentedAt(now);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        PatientConsent saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_CONSENT_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return PatientConsentMapper.toResponse(saved);
    }

    @Transactional
    public PatientConsentResponse revoke(UUID patientId, UUID consentId) {
        authorizationService.requirePermission("PATIENT_UPDATE");
        Patient patient = requirePatient(patientId);
        PatientConsent entity = requireConsent(patient.getId(), consentId);
        if (STATUS_REVOKED.equals(entity.getStatus())) {
            throw new ConflictException(ALREADY_REVOKED_CODE, "Consent has already been revoked");
        }
        Instant now = Instant.now();
        entity.setStatus(STATUS_REVOKED);
        entity.setRevokedAt(now);
        entity.setUpdatedAt(now);
        PatientConsent saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_CONSENT_REVOKE", AUDIT_ENTITY_TYPE, saved.getId()));
        return PatientConsentMapper.toResponse(saved);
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

    private PatientConsent requireConsent(UUID patientId, UUID consentId) {
        return repository.findByIdAndPatientId(consentId, patientId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Patient consent not found"));
    }
}
