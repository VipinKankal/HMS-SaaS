package com.hms.receptionist.service;

import com.hms.common.exception.BusinessRuleException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.response.PageResponse;
import com.hms.common.security.AuthorizationService;
import com.hms.ipd.entity.AdmissionType;
import com.hms.ipd.entity.Ward;
import com.hms.ipd.repository.AdmissionTypeRepository;
import com.hms.ipd.repository.WardRepository;
import com.hms.opd.service.NumberingService;
import com.hms.patient.entity.Patient;
import com.hms.patient.repository.PatientRepository;
import com.hms.receptionist.dto.request.AdmissionRequestCreateRequest;
import com.hms.receptionist.dto.request.AdmissionRequestUpdateRequest;
import com.hms.receptionist.dto.response.AdmissionRequestResponse;
import com.hms.receptionist.entity.AdmissionRequest;
import com.hms.receptionist.repository.AdmissionRequestRepository;
import com.hms.doctor.entity.DoctorProfile;
import com.hms.doctor.repository.DoctorProfileRepository;
import com.hms.receptionist.entity.DoctorAdmissionAdvice;
import com.hms.receptionist.repository.DoctorAdmissionAdviceRepository;
import com.hms.ipd.service.AdmissionService;
import com.hms.ipd.dto.response.AdmissionResponse;
import com.hms.common.idempotency.IdempotencyService;
import com.hms.receptionist.dto.response.AdmissionSlipResponse;
import com.hms.ipd.repository.AdmissionRepository;
import com.hms.organization.repository.OrganizationRepository;
import com.hms.branch.repository.BranchRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class AdmissionRequestService {

    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_PENDING_APPROVAL = "PENDING_APPROVAL";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final String STATUS_FINALIZED = "FINALIZED";

    private static final List<String> ACTIVE_STATUSES = List.of(
            STATUS_DRAFT, STATUS_PENDING_APPROVAL, STATUS_APPROVED);

    private final AdmissionRequestRepository admissionRequestRepository;
    private final PatientRepository patientRepository;
    private final DoctorProfileRepository doctorRepository;
    private final AdmissionTypeRepository admissionTypeRepository;
    private final WardRepository wardRepository;
    private final AuthorizationService authorizationService;
    private final NumberingService numberingService;
    private final DoctorAdmissionAdviceRepository adviceRepository;
    private final AdmissionService admissionService;
    private final IdempotencyService idempotencyService;
    private final AdmissionRepository canonicalAdmissionRepository;
    private final OrganizationRepository organizationRepository;
    private final BranchRepository branchRepository;

    public AdmissionRequestService(AdmissionRequestRepository admissionRequestRepository,
                                   PatientRepository patientRepository,
                                   DoctorProfileRepository doctorRepository,
                                   AdmissionTypeRepository admissionTypeRepository,
                                   WardRepository wardRepository,
                                   AuthorizationService authorizationService,
                                   NumberingService numberingService,
                                   DoctorAdmissionAdviceRepository adviceRepository,
                                   AdmissionService admissionService,
                                   IdempotencyService idempotencyService,
                                   AdmissionRepository canonicalAdmissionRepository,
                                   OrganizationRepository organizationRepository,
                                   BranchRepository branchRepository) {
        this.admissionRequestRepository = admissionRequestRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.admissionTypeRepository = admissionTypeRepository;
        this.wardRepository = wardRepository;
        this.authorizationService = authorizationService;
        this.numberingService = numberingService;
        this.adviceRepository = adviceRepository;
        this.admissionService = admissionService;
        this.idempotencyService = idempotencyService;
        this.canonicalAdmissionRepository = canonicalAdmissionRepository;
        this.organizationRepository = organizationRepository;
        this.branchRepository = branchRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdmissionRequestResponse> list(String status, int page, int size) {
        authorizationService.requirePermission("RECEP_ADMISSION_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();

        Page<AdmissionRequest> result;
        if (status != null && !status.isBlank()) {
            result = admissionRequestRepository.findByOrganizationIdAndBranchIdAndStatus(
                    orgId, branchId, status, PageRequest.of(page, size));
        } else {
            result = admissionRequestRepository.findByOrganizationIdAndBranchId(
                    orgId, branchId, PageRequest.of(page, size));
        }
        return PageResponse.from(result, this::toResponse);
    }

    @Transactional(readOnly = true)
    public AdmissionRequestResponse get(UUID id) {
        authorizationService.requirePermission("RECEP_ADMISSION_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();
        AdmissionRequest request = admissionRequestRepository.findByIdAndOrganizationId(id, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("ADMISSION_REQUEST_NOT_FOUND", "Admission request not found"));
        return toResponse(request);
    }

    @Transactional
    public AdmissionRequestResponse create(AdmissionRequestCreateRequest request) {
        authorizationService.requirePermission("RECEP_ADMISSION_CREATE");
        UUID orgId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();

        Patient patient = patientRepository.findById(request.getPatientId())
                .orElseThrow(() -> new ResourceNotFoundException("PATIENT_NOT_FOUND", "Patient not found"));
        authorizationService.requireOrganizationMatch(patient.getOrganizationId());

        DoctorProfile doctor = doctorRepository.findById(request.getDoctorId())
                .orElseThrow(() -> new ResourceNotFoundException("DOCTOR_NOT_FOUND", "Doctor not found"));
        DoctorAdmissionAdvice advice = adviceRepository.findByIdAndOrganizationId(request.getDoctorAdviceId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("ADVICE_NOT_FOUND", "Admission advice not found"));
        if (!branchId.equals(advice.getBranchId()) || !request.getPatientId().equals(advice.getPatientId())
                || !request.getDoctorId().equals(advice.getDoctorId()) || !"ACTIVE".equals(advice.getStatus())
                || (advice.getExpiresAt() != null && !advice.getExpiresAt().isAfter(Instant.now()))) {
            throw new BusinessRuleException("INVALID_ADMISSION_ADVICE", "Admission advice is not valid for this request");
        }

        if (admissionRequestRepository.existsByPatientIdAndStatusIn(request.getPatientId(), ACTIVE_STATUSES)) {
            throw new BusinessRuleException("DUPLICATE_ADMISSION_REQUEST",
                    "Patient already has an active admission request");
        }

        Instant now = Instant.now();
        AdmissionRequest entity = new AdmissionRequest();
        entity.setId(UUID.randomUUID());
        entity.setOrganizationId(orgId);
        entity.setBranchId(branchId);
        entity.setPatientId(request.getPatientId());
        entity.setDoctorId(request.getDoctorId());
        entity.setDoctorAdviceId(request.getDoctorAdviceId());
        entity.setAdmittingDoctorId(request.getAdmittingDoctorId());
        entity.setAdmissionTypeId(request.getAdmissionTypeId());
        entity.setPriority(request.getPriority() != null ? request.getPriority() : "NORMAL");
        entity.setPreferredWardId(request.getPreferredWardId());
        entity.setPreferredBedId(request.getPreferredBedId());
        entity.setAttendantName(request.getAttendantName());
        entity.setAttendantPhone(request.getAttendantPhone());
        entity.setAttendantRelationship(request.getAttendantRelationship());
        entity.setEmergencyContactName(request.getEmergencyContactName());
        entity.setEmergencyContactPhone(request.getEmergencyContactPhone());
        entity.setConsentDocumentId(request.getConsentDocumentId());
        entity.setReason(request.getReason());
        entity.setStatus(STATUS_DRAFT);
        entity.setRequestedBy(authorizationService.currentUserId());
        entity.setRequestedAt(now);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);

        AdmissionRequest saved = admissionRequestRepository.save(entity);
        return toResponse(saved);
    }

    @Transactional
    public AdmissionRequestResponse update(UUID id, AdmissionRequestUpdateRequest request) {
        authorizationService.requirePermission("RECEP_ADMISSION_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();

        AdmissionRequest entity = admissionRequestRepository.findByIdAndOrganizationId(id, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("ADMISSION_REQUEST_NOT_FOUND", "Admission request not found"));

        if (!STATUS_DRAFT.equals(entity.getStatus())) {
            throw new BusinessRuleException("INVALID_STATUS_UPDATE",
                    "Only draft admission requests can be edited");
        }

        if (request.getAdmissionTypeId() != null) entity.setAdmissionTypeId(request.getAdmissionTypeId());
        if (request.getPreferredWardId() != null) entity.setPreferredWardId(request.getPreferredWardId());
        if (request.getPreferredBedId() != null) entity.setPreferredBedId(request.getPreferredBedId());
        if (request.getAttendantName() != null) entity.setAttendantName(request.getAttendantName());
        if (request.getAttendantPhone() != null) entity.setAttendantPhone(request.getAttendantPhone());
        if (request.getAttendantRelationship() != null) entity.setAttendantRelationship(request.getAttendantRelationship());
        if (request.getEmergencyContactName() != null) entity.setEmergencyContactName(request.getEmergencyContactName());
        if (request.getEmergencyContactPhone() != null) entity.setEmergencyContactPhone(request.getEmergencyContactPhone());
        if (request.getConsentDocumentId() != null) entity.setConsentDocumentId(request.getConsentDocumentId());
        if (request.getReason() != null) entity.setReason(request.getReason());
        if (request.getPriority() != null) entity.setPriority(request.getPriority());

        entity.setUpdatedAt(Instant.now());
        AdmissionRequest saved = admissionRequestRepository.save(entity);
        return toResponse(saved);
    }

    @Transactional
    public AdmissionRequestResponse submitForApproval(UUID id) {
        authorizationService.requirePermission("RECEP_ADMISSION_CREATE");
        UUID orgId = authorizationService.requireOrganizationId();

        AdmissionRequest entity = admissionRequestRepository.findByIdAndOrganizationId(id, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("ADMISSION_REQUEST_NOT_FOUND", "Admission request not found"));

        if (!STATUS_DRAFT.equals(entity.getStatus())) {
            throw new BusinessRuleException("INVALID_TRANSITION",
                    "Only draft admission requests can be submitted");
        }

        entity.setStatus(STATUS_PENDING_APPROVAL);
        entity.setUpdatedAt(Instant.now());
        AdmissionRequest saved = admissionRequestRepository.save(entity);
        return toResponse(saved);
    }

    @Transactional
    public AdmissionRequestResponse approve(UUID id) {
        authorizationService.requirePermission("IPD_ADMISSION_UPDATE");
        AdmissionRequest entity = requireScoped(id);
        if (!STATUS_PENDING_APPROVAL.equals(entity.getStatus())) {
            throw new BusinessRuleException("INVALID_TRANSITION", "Only pending requests can be approved");
        }
        entity.setStatus(STATUS_APPROVED);
        entity.setApprovedBy(authorizationService.currentUserId());
        entity.setApprovedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
        return toResponse(admissionRequestRepository.save(entity));
    }

    @Transactional
    public AdmissionRequestResponse reject(UUID id, String reason) {
        authorizationService.requirePermission("IPD_ADMISSION_UPDATE");
        AdmissionRequest entity = requireScoped(id);
        if (!STATUS_PENDING_APPROVAL.equals(entity.getStatus())) throw new BusinessRuleException("INVALID_TRANSITION", "Only pending requests can be rejected");
        entity.setStatus(STATUS_REJECTED); entity.setRejectionReason(reason); entity.setUpdatedAt(Instant.now());
        return toResponse(admissionRequestRepository.save(entity));
    }

    @Transactional
    public AdmissionRequestResponse finalizeAdmission(UUID id) {
        authorizationService.requirePermission("IPD_ADMISSION_CREATE");
        authorizationService.requirePermission("IPD_BED_ASSIGN");
        AdmissionRequest entity = requireScoped(id);
        if (STATUS_FINALIZED.equals(entity.getStatus()) && entity.getAdmissionId() != null) return toResponse(entity);
        if (!STATUS_APPROVED.equals(entity.getStatus())) throw new BusinessRuleException("INVALID_TRANSITION", "Only approved requests can be finalized");
        DoctorAdmissionAdvice advice = adviceRepository.findByIdAndOrganizationIdForUpdate(entity.getDoctorAdviceId(), entity.getOrganizationId())
                .orElseThrow(() -> new ResourceNotFoundException("ADVICE_NOT_FOUND", "Admission advice not found"));
        if (!"ACTIVE".equals(advice.getStatus()) || !entity.getPatientId().equals(advice.getPatientId()) || !entity.getBranchId().equals(advice.getBranchId())) throw new BusinessRuleException("INVALID_ADMISSION_ADVICE", "Admission advice is no longer valid");
        AdmissionResponse admission = admissionService.create(new com.hms.ipd.dto.request.AdmissionRequest(entity.getPatientId(), entity.getAdmissionTypeId(), entity.getAdmittingDoctorId(), entity.getPreferredBedId(), entity.getReason()));
        advice.setStatus("CONSUMED");
        adviceRepository.save(advice);
        entity.setAdmissionId(admission.id()); entity.setStatus(STATUS_FINALIZED); entity.setFinalizedBy(authorizationService.currentUserId()); entity.setFinalizedAt(Instant.now()); entity.setUpdatedAt(Instant.now());
        return toResponse(admissionRequestRepository.save(entity));
    }

    @Transactional
    public AdmissionRequestResponse finalizeAdmissionIdempotent(UUID id, String idempotencyKey) {
        return idempotencyService.execute(idempotencyKey, "ADMISSION_REQUEST_FINALIZE:" + id,
                "IPD_ADMISSION_CREATE", java.util.Map.of("admissionRequestId", id),
                AdmissionRequestResponse.class, () -> finalizeAdmission(id));
    }

    @Transactional(readOnly = true)
    public AdmissionSlipResponse admissionSlip(UUID id) {
        authorizationService.requirePermission("RECEP_ADMISSION_VIEW");
        AdmissionRequest request = requireScoped(id);
        if (!STATUS_FINALIZED.equals(request.getStatus()) || request.getAdmissionId() == null) {
            throw new BusinessRuleException("ADMISSION_NOT_FINALIZED", "Admission slip is available after finalization");
        }
        var admission = canonicalAdmissionRepository.findById(request.getAdmissionId())
                .orElseThrow(() -> new ResourceNotFoundException("ADMISSION_NOT_FOUND", "Admission not found"));
        var organization = organizationRepository.findById(request.getOrganizationId()).orElseThrow();
        var branch = branchRepository.findByIdAndOrganizationId(request.getBranchId(), request.getOrganizationId()).orElseThrow();
        return new AdmissionSlipResponse(admission.getId(), admission.getAdmissionNumber(), admission.getPatientId(),
                request.getOrganizationId(), organization.getName(), request.getBranchId(), branch.getName(),
                request.getPreferredBedId(), admission.getAdmittingDoctorId(), admission.getAdmittedAt(), admission.getStatus());
    }

    private AdmissionRequest requireScoped(UUID id) {
        UUID orgId = authorizationService.requireOrganizationId(); UUID branchId = authorizationService.requireBranchId();
        AdmissionRequest entity = admissionRequestRepository.findByIdAndOrganizationId(id, orgId).orElseThrow(() -> new ResourceNotFoundException("ADMISSION_REQUEST_NOT_FOUND", "Admission request not found"));
        if (!branchId.equals(entity.getBranchId())) throw new com.hms.common.exception.AuthorizationException("BRANCH_ACCESS_DENIED", "Admission request belongs to a different branch");
        return entity;
    }

    @Transactional
    public AdmissionRequestResponse cancel(UUID id, String reason) {
        authorizationService.requirePermission("RECEP_ADMISSION_CREATE");
        UUID orgId = authorizationService.requireOrganizationId();

        AdmissionRequest entity = admissionRequestRepository.findByIdAndOrganizationId(id, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("ADMISSION_REQUEST_NOT_FOUND", "Admission request not found"));

        if (STATUS_APPROVED.equals(entity.getStatus()) || STATUS_FINALIZED.equals(entity.getStatus())) {
            throw new BusinessRuleException("INVALID_TRANSITION",
                    "Approved or finalized requests cannot be cancelled");
        }

        entity.setStatus(STATUS_CANCELLED);
        entity.setRejectionReason(reason);
        entity.setUpdatedAt(Instant.now());
        AdmissionRequest saved = admissionRequestRepository.save(entity);
        return toResponse(saved);
    }

    private AdmissionRequestResponse toResponse(AdmissionRequest entity) {
        AdmissionRequestResponse r = new AdmissionRequestResponse();
        r.setId(entity.getId());
        r.setOrganizationId(entity.getOrganizationId());
        r.setBranchId(entity.getBranchId());
        r.setPatientId(entity.getPatientId());
        r.setDoctorId(entity.getDoctorId());
        r.setAdmittingDoctorId(entity.getAdmittingDoctorId());
        r.setAdmissionTypeId(entity.getAdmissionTypeId());
        r.setStatus(entity.getStatus());
        r.setPriority(entity.getPriority());
        r.setPreferredWardId(entity.getPreferredWardId());
        r.setPreferredBedId(entity.getPreferredBedId());
        r.setAttendantName(entity.getAttendantName());
        r.setAttendantPhone(entity.getAttendantPhone());
        r.setAttendantRelationship(entity.getAttendantRelationship());
        r.setEmergencyContactName(entity.getEmergencyContactName());
        r.setEmergencyContactPhone(entity.getEmergencyContactPhone());
        r.setConsentDocumentId(entity.getConsentDocumentId());
        r.setReason(entity.getReason());
        r.setRejectionReason(entity.getRejectionReason());
        r.setRequestedBy(entity.getRequestedBy());
        r.setRequestedAt(entity.getRequestedAt());
        r.setApprovedBy(entity.getApprovedBy());
        r.setApprovedAt(entity.getApprovedAt());
        r.setFinalizedBy(entity.getFinalizedBy());
        r.setFinalizedAt(entity.getFinalizedAt());
        r.setCreatedAt(entity.getCreatedAt());
        r.setUpdatedAt(entity.getUpdatedAt());
        return r;
    }
}
