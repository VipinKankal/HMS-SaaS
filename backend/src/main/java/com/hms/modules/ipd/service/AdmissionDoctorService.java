package com.hms.modules.ipd.service;


import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.ipd.dto.request.AdmissionDoctorRequest;
import com.hms.modules.ipd.dto.response.AdmissionDoctorResponse;
import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.ipd.entity.AdmissionDoctor;
import com.hms.modules.ipd.mapper.AdmissionDoctorMapper;
import com.hms.modules.ipd.repository.AdmissionDoctorRepository;
import com.hms.modules.ipd.repository.AdmissionRepository;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
@Service
public class AdmissionDoctorService {

    private static final String NOT_FOUND_CODE = "ADMISSION_DOCTOR_NOT_FOUND";
    private static final String ADMISSION_NOT_FOUND_CODE = "ADMISSION_NOT_FOUND";
    private static final String ALREADY_EXISTS_CODE = "ADMISSION_DOCTOR_EXISTS";
    private static final String ACTIVE_STATUS = "ACTIVE";
    private static final String INACTIVE_STATUS = "INACTIVE";
    private static final String AUDIT_MODULE = "IPD";
    private static final String AUDIT_ENTITY_TYPE = "AdmissionDoctor";

    private final AdmissionDoctorRepository repository;
    private final AdmissionRepository admissionRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public AdmissionDoctorService(AdmissionDoctorRepository repository,
                                  AdmissionRepository admissionRepository,
                                  DoctorProfileRepository doctorProfileRepository,
                                  AuthorizationService authorizationService,
                                  AuditService auditService) {
        this.repository = repository;
        this.admissionRepository = admissionRepository;
        this.doctorProfileRepository = doctorProfileRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<AdmissionDoctorResponse> list(UUID admissionId) {
        requireViewAccess();
        requireAdmission(admissionId);
        return repository.findByAdmissionIdAndStatusOrderByAssignedAtAsc(admissionId, ACTIVE_STATUS)
                .stream()
                .map(AdmissionDoctorMapper::toResponse)
                .toList();
    }

    @Transactional
    public AdmissionDoctorResponse add(UUID admissionId, AdmissionDoctorRequest request) {
        authorizationService.requirePermission("IPD_ADMISSION_UPDATE");
        Admission admission = requireAdmission(admissionId);
        if (!doctorProfileRepository.existsByIdAndOrganizationAndBranch(
                request.doctorId(), admission.getOrganizationId(), admission.getBranchId())) {
            throw new ResourceNotFoundException("DOCTOR_NOT_FOUND", "Doctor not found");
        }
        if (repository.existsByAdmissionIdAndDoctorIdAndStatus(admissionId, request.doctorId(), ACTIVE_STATUS)) {
            throw new ConflictException(ALREADY_EXISTS_CODE,
                    "Doctor is already assigned to this admission");
        }
        Instant now = Instant.now();
        AdmissionDoctor entity = new AdmissionDoctor();
        entity.setAdmissionId(admissionId);
        entity.setDoctorId(request.doctorId());
        entity.setRoleType(request.roleType());
        entity.setIsPrimary(request.isPrimary() != null && request.isPrimary());
        entity.setAssignedAt(now);
        entity.setStatus(ACTIVE_STATUS);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        AdmissionDoctor saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "ADMISSION_DOCTOR_ASSIGN", AUDIT_ENTITY_TYPE, saved.getId()));
        return AdmissionDoctorMapper.toResponse(saved);
    }

    @Transactional
    public AdmissionDoctorResponse remove(UUID admissionId, UUID doctorId) {
        authorizationService.requirePermission("IPD_ADMISSION_UPDATE");
        requireAdmission(admissionId);
        AdmissionDoctor entity = repository
                .findFirstByAdmissionIdAndDoctorIdAndStatus(admissionId, doctorId, ACTIVE_STATUS)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE,
                        "Admission doctor assignment not found"));
        Instant now = Instant.now();
        entity.setStatus(INACTIVE_STATUS);
        entity.setRemovedAt(now);
        entity.setUpdatedAt(now);
        AdmissionDoctor saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "ADMISSION_DOCTOR_REMOVE", AUDIT_ENTITY_TYPE, saved.getId()));
        return AdmissionDoctorMapper.toResponse(saved);
    }

    private void requireViewAccess() {
        if (!authorizationService.hasRole("HOSPITAL_OWNER")) {
            authorizationService.requireAnyPermission("RECEP_ADMISSION_VIEW", "IPD_ADMISSION_VIEW");
        }
    }

    private Admission requireAdmission(UUID admissionId) {
        UUID organizationId = authorizationService.requireOrganizationId();
        Admission admission = admissionId == null ? null : admissionRepository
                .findByIdAndOrganizationId(admissionId, organizationId).orElse(null);
        if (admission == null || (!authorizationService.hasRole("HOSPITAL_OWNER")
                && !Objects.equals(admission.getBranchId(), authorizationService.requireBranchId()))) {
            throw new ResourceNotFoundException(ADMISSION_NOT_FOUND_CODE, "Admission not found");
        }
        return admission;
    }
}
