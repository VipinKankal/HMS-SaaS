package com.hms.modules.ipd.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.ipd.policy.AdmissionStateTransitionPolicy;
import com.hms.modules.ipd.dto.request.AdmissionRequest;
import com.hms.modules.ipd.dto.request.BedAssignmentRequest;
import com.hms.modules.ipd.dto.response.AdmissionResponse;
import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.ipd.mapper.AdmissionMapper;
import com.hms.modules.ipd.repository.AdmissionRepository;
import com.hms.modules.ipd.repository.AdmissionTypeRepository;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.repository.PatientRepository;
@Service
public class AdmissionService {

    private static final String NOT_FOUND_CODE = "ADMISSION_NOT_FOUND";
    private static final String ADMISSION_TYPE_NOT_FOUND_CODE = "ADMISSION_TYPE_NOT_FOUND";
    private static final String DEFAULT_STATUS = "ADMITTED";
    private static final String DISCHARGED_STATUS = "DISCHARGED";
    private static final String CANCELLED_STATUS = "CANCELLED";
    private static final Set<String> CLOSING_STATUSES = Set.of(DISCHARGED_STATUS, CANCELLED_STATUS);
    private static final String SEQUENCE_TYPE = "ADMISSION";
    private static final String NUMBER_PREFIX = "ADM-";
    private static final String AUDIT_MODULE = "IPD";
    private static final String AUDIT_ENTITY_TYPE = "Admission";

    private final AdmissionRepository repository;
    private final AdmissionTypeRepository admissionTypeRepository;
    private final PatientRepository patientRepository;
    private final BedAssignmentService bedAssignmentService;
    private final AdmissionStateTransitionPolicy transitionPolicy;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final NumberingService numberingService;
    private final IpdTariffSnapshots tariffSnapshots;
    private final IpdDischargeGate dischargeGate;

    public AdmissionService(AdmissionRepository repository,
                            AdmissionTypeRepository admissionTypeRepository,
                            PatientRepository patientRepository,
                            BedAssignmentService bedAssignmentService,
                            AdmissionStateTransitionPolicy transitionPolicy,
                            AuthorizationService authorizationService,
                            AuditService auditService,
                            NumberingService numberingService, IpdTariffSnapshots tariffSnapshots, IpdDischargeGate dischargeGate) {
        this.repository = repository;
        this.admissionTypeRepository = admissionTypeRepository;
        this.patientRepository = patientRepository;
        this.bedAssignmentService = bedAssignmentService;
        this.transitionPolicy = transitionPolicy;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.numberingService = numberingService;
        this.tariffSnapshots = tariffSnapshots;
        this.dischargeGate = dischargeGate;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdmissionResponse> list(UUID patientId, UUID doctorId, String status, int page, int size) {
        requireViewAccess();
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.hasRole("HOSPITAL_OWNER")
                ? null
                : authorizationService.requireBranchId();
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "admittedAt"));
        String statusFilter = status == null || status.isBlank() ? null : status;
        Page<Admission> results = repository.searchForTenant(
                organizationId, branchId, patientId, doctorId, statusFilter, pageable);
        return PageResponse.from(results, AdmissionMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public AdmissionResponse get(UUID id) {
        requireViewAccess();
        return AdmissionMapper.toResponse(require(id));
    }

    @Transactional
    public AdmissionResponse create(AdmissionRequest request) {
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        authorizationService.requirePermission("IPD_ADMISSION_CREATE");
        if (request.patientId() == null) {
            throw new BusinessValidationException("PATIENT_ID_REQUIRED", "The patientId is required");
        }
        if (authorizationService.hasRole("RECEPTIONIST") && request.bedId() == null) {
            throw new BusinessValidationException("BED_ID_REQUIRED",
                    "Receptionist admissions require an available, price-ready bed.");
        }
        validateAdmissionType(request.admissionTypeId(), organizationId);
        validatePatient(request.patientId(), organizationId, branchId);
        Admission entity = new Admission();
        AdmissionMapper.apply(entity, request);
        entity.setOrganizationId(organizationId);
        entity.setBranchId(branchId);
        entity.setPatientId(request.patientId());
        String number = numberingService.next(SEQUENCE_TYPE, organizationId, branchId, NUMBER_PREFIX);
        entity.setAdmissionNumber(number);
        Instant now = Instant.now();
        entity.setStatus(DEFAULT_STATUS);
        entity.setAdmittedAt(now);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        Admission saved = repository.save(entity);
        repository.flush();
        tariffSnapshots.admission(saved);
        if (request.bedId() != null) {
            bedAssignmentService.assignBedAt(saved.getId(),
                    new BedAssignmentRequest(request.bedId(), "INITIAL_ADMISSION"), now);
        }
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "ADMISSION_CREATE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId()));
        return AdmissionMapper.toResponse(saved);
    }

    @Transactional
    public AdmissionResponse update(UUID id, AdmissionRequest request) {
        Admission entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        authorizationService.requirePermission("IPD_ADMISSION_UPDATE");
        if (CLOSING_STATUSES.contains(entity.getStatus())) {
            throw new ConflictException("INVALID_ADMISSION_STATE",
                    "A closed admission cannot be updated");
        }
        validateAdmissionType(request.admissionTypeId(), entity.getOrganizationId());
        validatePatient(request.patientId(), entity.getOrganizationId(), entity.getBranchId());
        AdmissionMapper.apply(entity, request);
        entity.setUpdatedAt(Instant.now());
        Admission saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "ADMISSION_UPDATE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId()));
        return AdmissionMapper.toResponse(saved);
    }

    @Transactional
    public AdmissionResponse changeStatus(UUID id, String requestedStatus) {
        Admission entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        transitionPolicy.validate(entity.getStatus(), requestedStatus);
        if(DISCHARGED_STATUS.equals(requestedStatus)) dischargeGate.medical(id);
        Instant now = Instant.now();
        entity.setStatus(requestedStatus);
        if (CLOSING_STATUSES.contains(requestedStatus)) {
            if (DISCHARGED_STATUS.equals(requestedStatus) && entity.getDischargeAt() == null) {
                entity.setDischargeAt(now);
            }
            bedAssignmentService.releaseActiveBedAt(id, "ADMISSION_" + requestedStatus, now);
        }
        entity.setUpdatedAt(now);
        Admission saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "ADMISSION_STATUS_CHANGE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId()));
        return AdmissionMapper.toResponse(saved);
    }

    private void validateAdmissionType(UUID admissionTypeId, UUID organizationId) {
        if (admissionTypeId != null
                && !admissionTypeRepository.existsByIdAndOrganizationId(admissionTypeId, organizationId)) {
            throw new ResourceNotFoundException(ADMISSION_TYPE_NOT_FOUND_CODE, "Admission type not found");
        }
    }

    private void validatePatient(UUID patientId, UUID organizationId, UUID branchId) {
        Patient patient = patientRepository.findById(patientId).orElseThrow(() ->
                new ResourceNotFoundException("PATIENT_NOT_FOUND", "Patient not found"));
        if (!Objects.equals(patient.getOrganizationId(), organizationId)
                || (authorizationService.hasRole("RECEPTIONIST")
                    && !Objects.equals(patient.getBranchId(), branchId))) {
            throw new ResourceNotFoundException("PATIENT_NOT_FOUND", "Patient not found");
        }
    }

    private void requireViewAccess() {
        if (!authorizationService.hasRole("HOSPITAL_OWNER")) {
            authorizationService.requireAnyPermission("RECEP_ADMISSION_VIEW", "IPD_ADMISSION_VIEW");
        }
    }

    private Admission require(UUID id) {
        UUID organizationId = authorizationService.requireOrganizationId();
        Admission admission = repository.findByIdAndOrganizationId(id, organizationId).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Admission not found"));
        if (!authorizationService.hasRole("HOSPITAL_OWNER")
                && !Objects.equals(admission.getBranchId(), authorizationService.requireBranchId())) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Admission not found");
        }
        return admission;
    }
}
