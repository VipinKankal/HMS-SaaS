package com.hms.patient.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.hms.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.common.security.AuthorizationService;
import com.hms.opd.service.NumberingService;
import com.hms.patient.entity.Patient;
import com.hms.patient.mapper.PatientMapper;
import com.hms.patient.PatientRequest;
import com.hms.patient.PatientResponse;
import com.hms.patient.repository.PatientRepository;
@Service
public class PatientService {

    private static final String NOT_FOUND_CODE = "PATIENT_NOT_FOUND";
    private static final String DUPLICATE_CODE = "PATIENT_DUPLICATE";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String INACTIVE_STATUS = "INACTIVE";
    private static final String AUDIT_MODULE = "PATIENT";
    private static final String AUDIT_ENTITY_TYPE = "Patient";
    private static final String UHID_SEQUENCE_TYPE = "PATIENT";
    private static final String UHID_PREFIX = "UHID";

    private final PatientRepository repository;
    private final NumberingService numberingService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public PatientService(PatientRepository repository,
                          NumberingService numberingService,
                          AuthorizationService authorizationService,
                          AuditService auditService) {
        this.repository = repository;
        this.numberingService = numberingService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<PatientResponse> list(String q,
                                              String uhid,
                                              String status,
                                              UUID genderId,
                                              LocalDate dateOfBirth,
                                              int page,
                                              int size) {
        UUID organizationId = authorizationService.requireOrganizationId();
        Pageable pageable = PageRequests.of(page, size,
                Sort.by(Sort.Direction.ASC, PropertyPaths.path(Patient::getLastName)).and(Sort.by(Sort.Direction.ASC, PropertyPaths.path(Patient::getFirstName))));
        Page<Patient> results = repository.searchWithContactsAndIdentifiers(
                organizationId,
                blankToNull(q),
                blankToNull(uhid),
                blankToNull(status),
                genderId,
                dateOfBirth,
                pageable);
        return PageResponse.from(results, PatientMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PatientResponse get(UUID id) {
        Patient entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        return PatientMapper.toResponse(entity);
    }

    @Transactional
    public PatientResponse create(PatientRequest request) {
        UUID organizationId = authorizationService.requireOrganizationId();
        String uhid = numberingService.next(UHID_SEQUENCE_TYPE, organizationId, null, UHID_PREFIX);
        if (repository.existsByOrganizationIdAndUhid(organizationId, uhid)) {
            throw new ConflictException(DUPLICATE_CODE,
                    "A patient with the generated UHID already exists");
        }
        Patient entity = new Patient();
        PatientMapper.apply(entity, request);
        entity.setOrganizationId(organizationId);
        entity.setUhid(uhid);
        entity.setStatus(DEFAULT_STATUS);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        Patient saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return PatientMapper.toResponse(saved);
    }

    @Transactional
    public PatientResponse update(UUID id, PatientRequest request) {
        Patient entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        PatientMapper.apply(entity, request);
        entity.setUpdatedAt(Instant.now());
        Patient saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return PatientMapper.toResponse(saved);
    }

    @Transactional
    public PatientResponse archive(UUID id) {
        Patient entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        entity.setStatus(INACTIVE_STATUS);
        entity.setUpdatedAt(Instant.now());
        Patient saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_ARCHIVE", AUDIT_ENTITY_TYPE, saved.getId()));
        return PatientMapper.toResponse(saved);
    }

    private Patient require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Patient not found"));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
