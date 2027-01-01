package com.hms.modules.patient.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.patient.dto.request.PatientVitalRequest;
import com.hms.modules.patient.dto.response.PatientVitalResponse;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.entity.PatientVital;
import com.hms.modules.patient.mapper.PatientVitalMapper;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.modules.patient.repository.PatientVitalRepository;

/**
 * Records and retrieves patient vitals. Exposed as a public, reusable service
 * so other modules
 * (OPD, IPD) can persist vitals against the same {@code patient_vitals} store.
 */
@Service
public class PatientVitalService {

    private static final String PATIENT_NOT_FOUND_CODE = "PATIENT_NOT_FOUND";
    private static final String AUDIT_MODULE = "PATIENT";
    private static final String AUDIT_ENTITY_TYPE = "PatientVital";

    private final PatientVitalRepository repository;
    private final PatientRepository patientRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    public PatientVitalService(PatientVitalRepository repository,
            PatientRepository patientRepository,
            AuthorizationService authorizationService,
            AuditService auditService,
            org.springframework.jdbc.core.JdbcTemplate jdbc) {
        this.repository = repository;
        this.patientRepository = patientRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.jdbc = jdbc;
    }

    @Transactional
    public PatientVitalResponse record(UUID patientId, PatientVitalRequest request) {
        Patient patient = requirePatient(patientId);
        if (authorizationService.hasRole("DOCTOR") && request.opdVisitId() != null
                && !Integer.valueOf(1).equals(jdbc.queryForObject("""
                        SELECT count(*) FROM opd_visits
                        WHERE id = ? AND patient_id = ? AND organization_id = ?
                          AND branch_id = ? AND doctor_id = ?
                        """, Integer.class, request.opdVisitId(), patientId, patient.getOrganizationId(),
                        authorizationService.requireBranchId(), authorizationService.currentUserId()))) {
            throw new ResourceNotFoundException(PATIENT_NOT_FOUND_CODE, "Patient not found");
        }
        PatientVital entity = new PatientVital();
        PatientVitalMapper.apply(entity, request);
        entity.setPatientId(patient.getId());
        entity.setRecordedBy(authorizationService.currentUserId());
        Instant now = Instant.now();
        entity.setRecordedAt(request.recordedAt() == null ? now : request.recordedAt());
        entity.setCreatedAt(now);
        PatientVital saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_VITAL_RECORD", AUDIT_ENTITY_TYPE, saved.getId()));
        return PatientVitalMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<PatientVitalResponse> listByPatient(UUID patientId, int page, int size) {
        requirePatient(patientId);
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "recordedAt"));
        Page<PatientVital> results;
        if (authorizationService.hasRole("DOCTOR")) {
            List<UUID> visitIds = jdbc.queryForList("""
                    SELECT id FROM opd_visits
                    WHERE patient_id = ? AND organization_id = ? AND branch_id = ? AND doctor_id = ?
                    """, UUID.class, patientId, authorizationService.requireOrganizationId(),
                    authorizationService.requireBranchId(), authorizationService.currentUserId());
            results = visitIds.isEmpty()
                    ? Page.empty(pageable)
                    : repository.findByPatientIdAndOpdVisitIdIn(patientId, visitIds, pageable);
        } else {
            results = repository.findByPatientId(patientId, pageable);
        }
        return PageResponse.from(results, PatientVitalMapper::toResponse);
    }

    private Patient requirePatient(UUID patientId) {
        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException(PATIENT_NOT_FOUND_CODE, "Patient not found"));
        authorizationService.requireOrganizationMatch(patient.getOrganizationId());
        if (authorizationService.hasRole("DOCTOR")) {
            UUID branchId = authorizationService.requireBranchId();
            UUID userId = authorizationService.currentUserId();
            if (patient.getBranchId() != null && !branchId.equals(patient.getBranchId())) {
                throw new ResourceNotFoundException(PATIENT_NOT_FOUND_CODE, "Patient not found");
            }
            Integer assigned = jdbc.queryForObject("""
                    SELECT CASE WHEN EXISTS (
                        SELECT 1
                        FROM appointments a
                        JOIN doctor_profiles d ON d.id = a.doctor_id
                        WHERE a.patient_id = ? AND a.organization_id = ? AND a.branch_id = ?
                          AND d.user_id = ? AND d.status = 'ACTIVE'
                    ) OR EXISTS (
                        SELECT 1
                        FROM opd_visits v
                        WHERE v.patient_id = ? AND v.organization_id = ? AND v.branch_id = ?
                          AND v.doctor_id = ?
                    ) THEN 1 ELSE 0 END
                    """, Integer.class, patientId, patient.getOrganizationId(), branchId, userId,
                    patientId, patient.getOrganizationId(), branchId, userId);
            if (!Integer.valueOf(1).equals(assigned)) {
                throw new ResourceNotFoundException(PATIENT_NOT_FOUND_CODE, "Patient not found");
            }
        }
        return patient;
    }
}
