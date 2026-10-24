package com.hms.modules.patient.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.mapper.PatientMapper;
import com.hms.modules.patient.dto.request.PatientRequest;
import com.hms.modules.patient.dto.response.PatientResponse;
import com.hms.modules.patient.repository.PatientRepository;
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
        UUID branchId = authorizationService.hasRole("RECEPTIONIST") ? authorizationService.requireBranchId() : null;
        Pageable pageable = PageRequests.of(page, size,
                Sort.by(Sort.Direction.ASC, PropertyPaths.path(Patient::getLastName)).and(Sort.by(Sort.Direction.ASC, PropertyPaths.path(Patient::getFirstName))));
        String query = blankToNull(q);
        String patientUhid = blankToNull(uhid);
        String patientStatus = blankToNull(status);
        Specification<Patient> criteria = (root, ignored, builder) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            predicates.add(builder.equal(root.get("organizationId"), organizationId));
            if (branchId != null) predicates.add(builder.equal(root.get("branchId"), branchId));
            if (patientStatus != null) predicates.add(builder.equal(root.get("status"), patientStatus));
            if (genderId != null) predicates.add(builder.equal(root.get("genderId"), genderId));
            if (dateOfBirth != null) predicates.add(builder.equal(root.get("dateOfBirth"), dateOfBirth));
            if (patientUhid != null) predicates.add(builder.equal(builder.lower(root.get("uhid")), patientUhid.toLowerCase()));
            if (query != null) {
                String pattern = "%" + query.toLowerCase() + "%";
                predicates.add(builder.or(
                        builder.like(builder.lower(root.get("uhid")), pattern),
                        builder.like(builder.lower(root.get("firstName")), pattern),
                        builder.like(builder.lower(builder.coalesce(root.get("middleName"), "")), pattern),
                        builder.like(builder.lower(root.get("lastName")), pattern)));
            }
            return builder.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
        // Contacts and permitted identifiers are part of the existing patient-search contract.
        // This allows authorized reception staff to find a possible shared-mobile match without
        // treating that match as a duplicate or a relationship.
        Page<Patient> results = query == null
                ? repository.findAll(criteria, pageable)
                : repository.searchWithContactsAndIdentifiers(organizationId, branchId, query, patientUhid,
                        patientStatus, genderId, dateOfBirth, pageable);
        return PageResponse.from(results, PatientMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PatientResponse get(UUID id) {
        Patient entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (authorizationService.hasRole("RECEPTIONIST")
                && !authorizationService.requireBranchId().equals(entity.getBranchId())) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Patient not found");
        }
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
