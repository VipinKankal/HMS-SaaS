package com.hms.modules.ipd.service;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.InvalidStateTransitionException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.ipd.dto.request.CoveringDoctorAuthorizationRequest;
import com.hms.modules.ipd.dto.request.CoveringDoctorRevocationRequest;
import com.hms.modules.ipd.dto.request.DischargeClearanceDecisionRequest;
import com.hms.modules.ipd.dto.request.DischargeRequest;
import com.hms.modules.ipd.dto.request.MedicalClearanceReviewRequest;
import com.hms.modules.ipd.dto.response.CoveringDoctorAuthorizationResponse;
import com.hms.modules.ipd.dto.response.DischargeClearanceResponse;
import com.hms.modules.ipd.dto.response.DischargeBillingResponse;
import com.hms.modules.ipd.dto.response.DischargeResponse;
import com.hms.modules.ipd.dto.response.DischargeWorkflowResponse;
import com.hms.modules.ipd.dto.response.MedicalClearanceDecisionHistoryResponse;
import com.hms.modules.ipd.dto.response.MedicalClearanceDetailsResponse;
import com.hms.modules.ipd.dto.response.PendingDischargeClearanceResponse;
import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.ipd.entity.Discharge;
import com.hms.modules.ipd.mapper.DischargeMapper;
import com.hms.modules.ipd.repository.AdmissionRepository;
import com.hms.modules.ipd.repository.DischargeRepository;
import com.hms.modules.opd.service.NumberingService;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
public class DischargeService {

    private static final String NOT_FOUND_CODE = "DISCHARGE_NOT_FOUND";
    private static final String ADMISSION_NOT_FOUND_CODE = "ADMISSION_NOT_FOUND";
    private static final String ALREADY_EXISTS_CODE = "DISCHARGE_ALREADY_EXISTS";
    private static final String INVALID_ADMISSION_STATE_CODE = "INVALID_ADMISSION_STATE";
    private static final String DRAFT_STATUS = "DRAFT";
    private static final String FINALIZED_STATUS = "FINALIZED";
    private static final String DISCHARGED_STATUS = "DISCHARGED";
    private static final Set<String> OPEN_ADMISSION_STATUSES = Set.of("ADMITTED", "ON_HOLD");
    private static final String SEQUENCE_TYPE = "DISCHARGE";
    private static final String NUMBER_PREFIX = "DIS-";
    private static final String AUDIT_MODULE = "IPD";
    private static final String AUDIT_ENTITY_TYPE = "Discharge";

    private final DischargeRepository repository;
    private final AdmissionRepository admissionRepository;
    private final BedAssignmentService bedAssignmentService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final NumberingService numberingService;
    private final IpdDischargeGate dischargeGate;
    private final IpdBillingService billingService;
    private final IpdMedicalClearanceAuthorizationService medicalClearanceAuthorization;
    private final JdbcTemplate jdbc;

    public DischargeService(DischargeRepository repository,
                           AdmissionRepository admissionRepository,
                           BedAssignmentService bedAssignmentService,
                           AuthorizationService authorizationService,
                           AuditService auditService,
                           NumberingService numberingService,
                           IpdDischargeGate dischargeGate,
                           IpdBillingService billingService,
                           IpdMedicalClearanceAuthorizationService medicalClearanceAuthorization,
                           JdbcTemplate jdbc) {
        this.repository = repository;
        this.admissionRepository = admissionRepository;
        this.bedAssignmentService = bedAssignmentService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.numberingService = numberingService;
        this.dischargeGate = dischargeGate;
        this.billingService = billingService;
        this.medicalClearanceAuthorization = medicalClearanceAuthorization;
        this.jdbc = jdbc;
    }

    @Transactional
    public DischargeResponse create(UUID admissionId, DischargeRequest request) {
        authorizationService.requireAnyRole("HOSPITAL_ADMIN", "HOSPITAL_OWNER", "DOCTOR", "RECEPTIONIST");
        authorizationService.requirePermission("IPD_DISCHARGE");
        Admission admission = requireAdmissionForUpdate(admissionId);
        requireOpenAdmission(admission);
        Discharge existing = repository.findActiveWorkflowForUpdate(admissionId).orElse(null);
        if (existing != null) {
            if (DRAFT_STATUS.equals(existing.getStatus())
                    && Objects.equals(existing.getEffectiveDischargeAt(), request.effectiveDischargeAt())) {
                billingService.postFinalChargesForDischarge(admissionId);
                return DischargeMapper.toResponse(existing);
            }
            throw new ConflictException(ALREADY_EXISTS_CODE,
                    "A discharge workflow already exists for this admission");
        }

        Instant now = Instant.now();
        if (request.effectiveDischargeAt() == null
                || request.effectiveDischargeAt().isAfter(now)
                || admission.getAdmittedAt() == null
                || request.effectiveDischargeAt().isBefore(admission.getAdmittedAt())) {
            throw new BusinessValidationException("INVALID_EFFECTIVE_DISCHARGE_AT",
                    "The effective discharge time must be between admission and the current time");
        }
        var assignment = bedAssignmentService.requireActiveAssignmentForDischarge(admission);
        if (assignment.assignedAt() == null || request.effectiveDischargeAt().isBefore(assignment.assignedAt())) {
            throw new BusinessValidationException("INVALID_EFFECTIVE_DISCHARGE_AT",
                    "The effective discharge time cannot precede the current bed assignment");
        }

        Discharge entity = new Discharge();
        entity.setAdmissionId(admissionId);
        DischargeMapper.apply(entity, request);
        entity.setDischargeNumber(numberingService.next(
                SEQUENCE_TYPE, admission.getOrganizationId(), admission.getBranchId(), NUMBER_PREFIX));
        entity.setStatus(DRAFT_STATUS);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        Discharge saved = repository.save(entity);
        repository.flush();
        billingService.postFinalChargesForDischarge(admissionId);
        ensurePendingClearances(admission, now);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "DISCHARGE_DRAFT_CREATE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(admission.getPatientId()));
        return DischargeMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public DischargeResponse get(UUID admissionId) {
        requireViewAccess();
        requireAdmission(admissionId);
        return DischargeMapper.toResponse(requireDischargeByAdmission(admissionId));
    }

    @Transactional(readOnly = true)
    public DischargeWorkflowResponse workflow(UUID admissionId) {
        requireViewAccess();
        Admission admission = requireAdmission(admissionId);
        Discharge discharge = requireDischargeByAdmission(admissionId);
        return workflowResponse(admission, discharge);
    }

    @Transactional(readOnly = true)
    public List<PendingDischargeClearanceResponse> pendingClearances(String clearanceType) {
        String type = normalizeClearanceType(clearanceType);
        requireMedicalClearanceType(type);
        var actor = medicalClearanceAuthorization.requireActiveDoctor();
        return jdbc.query("""
                select a.id, a.admission_number, a.patient_id, a.admitted_at,
                       d.effective_discharge_at, c.clearance_type, c.created_at,
                       p.uhid, concat_ws(' ', p.first_name, p.middle_name, p.last_name) as patient_name,
                       b.name as branch_name,
                       coalesce(concat_ws(' ', tu.first_name, tu.middle_name, tu.last_name), td.doctor_name)
                           as treating_doctor_name,
                       d.diagnosis_summary, d.treatment_summary
                from discharge_clearances c
                join admissions a on a.id = c.admission_id
                join discharges d on d.admission_id = a.id and d.status = 'DRAFT'
                join patients p on p.id = a.patient_id and p.organization_id = a.organization_id
                join branches b on b.id = a.branch_id and b.organization_id = a.organization_id
                left join doctor_profiles ap on ap.id = a.admitting_doctor_id
                left join users tu on tu.id = ap.user_id
                left join lateral (
                    select concat_ws(' ', u.first_name, u.middle_name, u.last_name) as doctor_name
                    from admission_doctors ad
                    join doctor_profiles dp on dp.id = ad.doctor_id and dp.status = 'ACTIVE'
                    join users u on u.id = dp.user_id
                    where ad.admission_id = a.id and ad.status = 'ACTIVE'
                      and upper(ad.role_type) = 'TREATING'
                    order by ad.is_primary desc nulls last, ad.assigned_at, ad.id
                    limit 1
                ) td on true
                where c.organization_id = ? and c.branch_id = ?
                  and a.organization_id = ? and a.branch_id = ? and b.status = 'ACTIVE'
                  and c.clearance_type = ? and c.status = 'PENDING'
                  and a.status in ('ADMITTED', 'ON_HOLD')
                  and (
                    a.admitting_doctor_id = ?
                    or exists (
                        select 1 from admission_doctors ad
                        where ad.admission_id = a.id and ad.doctor_id = ?
                          and ad.status = 'ACTIVE' and upper(ad.role_type) = 'TREATING'
                    )
                    or exists (
                        select 1 from ipd_covering_doctor_authorizations ca
                        where ca.organization_id = a.organization_id and ca.branch_id = a.branch_id
                          and ca.admission_id = a.id and ca.doctor_profile_id = ?
                          and ca.revoked_at is null and ca.valid_from <= NOW() and ca.valid_until > NOW()
                    )
                  )
                order by c.created_at, a.admission_number
                """, (rs, row) -> new PendingDischargeClearanceResponse(
                rs.getObject("id", UUID.class),
                rs.getString("admission_number"),
                rs.getObject("patient_id", UUID.class),
                instant(rs.getTimestamp("admitted_at")),
                instant(rs.getTimestamp("effective_discharge_at")),
                rs.getString("clearance_type"),
                instant(rs.getTimestamp("created_at")),
                rs.getString("patient_name"),
                rs.getString("uhid"),
                rs.getString("branch_name"),
                rs.getString("treating_doctor_name"),
                rs.getString("diagnosis_summary"),
                rs.getString("treatment_summary")),
                actor.organizationId(), actor.branchId(), actor.organizationId(), actor.branchId(), type,
                actor.doctorProfileId(), actor.doctorProfileId(), actor.doctorProfileId());
    }

    @Transactional
    public DischargeWorkflowResponse decideClearance(
            UUID admissionId, String clearanceType, DischargeClearanceDecisionRequest request) {
        String type = normalizeClearanceType(clearanceType);
        requireMedicalClearanceType(type);
        String decision = request.decision().trim().toUpperCase();
        if ("APPROVE".equals(decision)) decision = "APPROVED";
        if ("REJECT".equals(decision)) decision = "REJECTED";
        if (!Set.of("APPROVED", "REJECTED").contains(decision)) {
            throw new BusinessValidationException("INVALID_CLEARANCE_DECISION",
                    "Medical clearance decision must be APPROVED or REJECTED");
        }
        if (request.remarks() == null || request.remarks().isBlank()) {
            throw new BusinessValidationException("MEDICAL_CLEARANCE_REMARKS_REQUIRED",
                    "Remarks are required for a medical clearance decision");
        }

        Admission admission = requireAdmissionForUpdate(admissionId);
        requireOpenAdmission(admission);
        var actor = medicalClearanceAuthorization.requireAuthorizedDoctor(admission);
        Discharge discharge = repository.findActiveWorkflowForUpdate(admissionId).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Discharge draft not found"));
        if (!DRAFT_STATUS.equals(discharge.getStatus())) {
            throw new ConflictException(ALREADY_EXISTS_CODE, "Clearance decisions require a discharge draft");
        }
        UUID organizationId = admission.getOrganizationId();
        UUID branchId = admission.getBranchId();
        var clearance = jdbc.queryForList("""
                select id, status, organization_id, branch_id, clearance_type from discharge_clearances
                where admission_id = ? and organization_id = ? and branch_id = ? and clearance_type = ?
                for update
                """, admissionId, organizationId, branchId, type);
        if (clearance.isEmpty()) {
            throw new ResourceNotFoundException("DISCHARGE_CLEARANCE_NOT_FOUND", "Clearance is unavailable");
        }
        String currentStatus = String.valueOf(clearance.getFirst().get("status"));
        if (!"PENDING".equals(currentStatus)) {
            if (decision.equals(currentStatus) || ("APPROVED".equals(decision) && "CLEARED".equals(currentStatus))) {
                throw new ConflictException(
                        "CLEARANCE_ALREADY_DECIDED", "This clearance decision is already recorded");
            }
            throw new ConflictException("MEDICAL_CLEARANCE_REVIEW_REQUIRED",
                    "Request an audited medical re-review before recording another decision");
        }
        if (decision.equals(currentStatus)) {
            throw new ConflictException("CLEARANCE_ALREADY_DECIDED", "This clearance decision is already recorded");
        }
        Instant now = Instant.now();
        UUID actorId = actor.userId();
        String remarks = request.remarks().trim();
        UUID previousDecisionId = latestMedicalDecisionId(admission);
        jdbc.update("""
                update discharge_clearances
                set status = ?, cleared_by = ?, cleared_at = ?, notes = ?, updated_at = ?
                where id = ? and organization_id = ? and branch_id = ?
                """, decision, actorId, Timestamp.from(now), remarks, Timestamp.from(now),
                clearance.getFirst().get("id"), organizationId, branchId);
        recordClearanceHistory((UUID) clearance.getFirst().get("id"), organizationId, branchId,
                admissionId, type, decision, actorId, remarks, now);
        jdbc.update("""
                insert into ipd_medical_clearance_decisions
                    (id, organization_id, branch_id, admission_id, clearance_id,
                     doctor_user_id, doctor_profile_id, authorization_type, event_type, decision,
                     decided_at, remarks, covering_authorization_id, previous_decision_id)
                values (?, ?, ?, ?, ?, ?, ?, ?, 'DECISION', ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), organizationId, branchId, admissionId,
                clearance.getFirst().get("id"), actor.userId(), actor.doctorProfileId(),
                actor.authorizationType(), decision, Timestamp.from(now), remarks,
                actor.coveringAuthorizationId(), previousDecisionId);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, type + "_DISCHARGE_CLEARANCE_" + decision,
                AUDIT_ENTITY_TYPE, discharge.getId()).withPatient(admission.getPatientId()));
        return workflowResponse(admission, discharge);
    }

    @Transactional(readOnly = true)
    public MedicalClearanceDetailsResponse medicalClearanceDetails(UUID admissionId) {
        Admission admission = requireAdmission(admissionId);
        var actor = medicalClearanceAuthorization.requireAuthorizedDoctor(admission);
        Discharge discharge = requireDischargeByAdmission(admissionId);
        var details = jdbc.queryForMap("""
                select a.admission_number, a.status as admission_status, a.admitted_at,
                       p.uhid, concat_ws(' ', p.first_name, p.middle_name, p.last_name) as patient_name,
                       b.name as branch_name,
                       coalesce(concat_ws(' ', tu.first_name, tu.middle_name, tu.last_name), td.doctor_name)
                           as treating_doctor_name
                from admissions a
                join patients p on p.id = a.patient_id and p.organization_id = a.organization_id
                join branches b on b.id = a.branch_id and b.organization_id = a.organization_id
                left join doctor_profiles ap on ap.id = a.admitting_doctor_id
                left join users tu on tu.id = ap.user_id
                left join lateral (
                    select concat_ws(' ', u.first_name, u.middle_name, u.last_name) as doctor_name
                    from admission_doctors ad
                    join doctor_profiles dp on dp.id = ad.doctor_id and dp.status = 'ACTIVE'
                    join users u on u.id = dp.user_id
                    where ad.admission_id = a.id and ad.status = 'ACTIVE'
                      and upper(ad.role_type) = 'TREATING'
                    order by ad.is_primary desc nulls last, ad.assigned_at, ad.id
                    limit 1
                ) td on true
                where a.id = ? and a.organization_id = ? and a.branch_id = ?
                """, admissionId, actor.organizationId(), actor.branchId());
        List<CoveringDoctorAuthorizationResponse> coveringAuthorizations =
                coveringAuthorizationResponses(admission);
        boolean canManageCoveringDoctors = "TREATING_DOCTOR".equals(actor.authorizationType());
        return new MedicalClearanceDetailsResponse(
                admission.getId(),
                (String) details.get("admission_number"),
                admission.getPatientId(),
                (String) details.get("patient_name"),
                (String) details.get("uhid"),
                admission.getBranchId(),
                (String) details.get("branch_name"),
                (String) details.get("admission_status"),
                instant((Timestamp) details.get("admitted_at")),
                (String) details.get("treating_doctor_name"),
                DischargeMapper.toResponse(discharge),
                clearance(admission, "MEDICAL"),
                canManageCoveringDoctors,
                coveringAuthorizations,
                canManageCoveringDoctors
                        ? medicalClearanceAuthorization.coveringDoctorCandidates(
                                admission.getOrganizationId(), admission.getBranchId(), actor.doctorProfileId())
                        : List.of(),
                decisionHistory(admission));
    }

    @Transactional
    public DischargeWorkflowResponse requestMedicalReReview(
            UUID admissionId, MedicalClearanceReviewRequest request) {
        if (request == null || request.remarks() == null || request.remarks().isBlank()) {
            throw new BusinessValidationException("MEDICAL_CLEARANCE_REMARKS_REQUIRED",
                    "A reason is required to request medical re-review");
        }
        Admission admission = requireAdmissionForUpdate(admissionId);
        requireOpenAdmission(admission);
        var actor = medicalClearanceAuthorization.requireAuthorizedDoctor(admission);
        Discharge discharge = repository.findActiveWorkflowForUpdate(admissionId).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Discharge draft not found"));
        if (!DRAFT_STATUS.equals(discharge.getStatus())) {
            throw new ConflictException("MEDICAL_CLEARANCE_REVIEW_REQUIRED",
                    "Re-review requires an active discharge draft");
        }
        var rows = jdbc.queryForList("""
                select id, status from discharge_clearances
                where admission_id = ? and organization_id = ? and branch_id = ?
                  and clearance_type = 'MEDICAL'
                for update
                """, admissionId, admission.getOrganizationId(), admission.getBranchId());
        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("DISCHARGE_CLEARANCE_NOT_FOUND", "Medical clearance is unavailable");
        }
        String currentStatus = String.valueOf(rows.getFirst().get("status"));
        if ("PENDING".equals(currentStatus)) {
            throw new ConflictException("MEDICAL_CLEARANCE_ALREADY_PENDING",
                    "Medical clearance is already pending review");
        }
        Instant now = Instant.now();
        UUID clearanceId = (UUID) rows.getFirst().get("id");
        String remarks = request.remarks().trim();
        UUID previousDecisionId = latestMedicalDecisionId(admission);
        jdbc.update("""
                update discharge_clearances
                set status = 'PENDING', cleared_by = null, cleared_at = null, notes = null, updated_at = ?
                where id = ? and organization_id = ? and branch_id = ?
                """, Timestamp.from(now), clearanceId, admission.getOrganizationId(), admission.getBranchId());
        recordClearanceHistory(clearanceId, admission.getOrganizationId(), admission.getBranchId(),
                admissionId, "MEDICAL", "PENDING", actor.userId(), "Re-review requested: " + remarks, now);
        jdbc.update("""
                insert into ipd_medical_clearance_decisions
                    (id, organization_id, branch_id, admission_id, clearance_id,
                     doctor_user_id, doctor_profile_id, authorization_type, event_type, decision,
                     decided_at, remarks, covering_authorization_id, previous_decision_id)
                values (?, ?, ?, ?, ?, ?, ?, ?, 'REVIEW_REQUESTED', null, ?, ?, ?, ?)
                """, UUID.randomUUID(), admission.getOrganizationId(), admission.getBranchId(),
                admissionId, clearanceId, actor.userId(), actor.doctorProfileId(),
                actor.authorizationType(), Timestamp.from(now), remarks,
                actor.coveringAuthorizationId(), previousDecisionId);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "MEDICAL_DISCHARGE_CLEARANCE_REVIEW_REQUESTED",
                AUDIT_ENTITY_TYPE, discharge.getId()).withPatient(admission.getPatientId()));
        return workflowResponse(admission, discharge);
    }

    @Transactional(readOnly = true)
    public List<CoveringDoctorAuthorizationResponse> coveringDoctorAuthorizations(UUID admissionId) {
        Admission admission = requireAdmission(admissionId);
        medicalClearanceAuthorization.requireAuthorizedDoctor(admission);
        return coveringAuthorizationResponses(admission);
    }

    @Transactional
    public CoveringDoctorAuthorizationResponse authorizeCoveringDoctor(
            UUID admissionId, CoveringDoctorAuthorizationRequest request) {
        Admission admission = requireAdmissionForUpdate(admissionId);
        var actor = medicalClearanceAuthorization.requireTreatingDoctor(admission);
        if (request == null || request.doctorProfileId() == null
                || request.validFrom() == null || request.validUntil() == null
                || !request.validUntil().isAfter(Instant.now())
                || !request.validUntil().isAfter(request.validFrom())
                || (admission.getAdmittedAt() != null
                    && request.validFrom().isBefore(admission.getAdmittedAt()))) {
            throw new BusinessValidationException("INVALID_COVERING_DOCTOR_PERIOD",
                    "Cover authorization must have a valid period within the admission");
        }
        if (request.doctorProfileId().equals(actor.doctorProfileId())
                || !medicalClearanceAuthorization.isActiveDoctor(
                        request.doctorProfileId(), admission.getOrganizationId(), admission.getBranchId())) {
            throw new ResourceNotFoundException("DOCTOR_NOT_FOUND",
                    "An active doctor assigned to this hospital branch is required");
        }
        Boolean overlapping = jdbc.queryForObject("""
                select exists (
                    select 1 from ipd_covering_doctor_authorizations
                    where organization_id = ? and branch_id = ? and admission_id = ?
                      and doctor_profile_id = ? and revoked_at is null
                      and valid_from < ? and valid_until > ?
                )
                """, Boolean.class, admission.getOrganizationId(), admission.getBranchId(),
                admissionId, request.doctorProfileId(), Timestamp.from(request.validUntil()),
                Timestamp.from(request.validFrom()));
        if (Boolean.TRUE.equals(overlapping)) {
            throw new ConflictException("COVERING_DOCTOR_AUTHORIZATION_OVERLAP",
                    "This doctor already has an overlapping covering authorization");
        }
        Instant now = Instant.now();
        UUID authorizationId = UUID.randomUUID();
        jdbc.update("""
                insert into ipd_covering_doctor_authorizations
                    (id, organization_id, branch_id, admission_id, doctor_profile_id,
                     authorized_by_user_id, authorized_at, valid_from, valid_until,
                     created_at, updated_at)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, authorizationId, admission.getOrganizationId(), admission.getBranchId(),
                admissionId, request.doctorProfileId(), actor.userId(), Timestamp.from(now),
                Timestamp.from(request.validFrom()), Timestamp.from(request.validUntil()),
                Timestamp.from(now), Timestamp.from(now));
        jdbc.update("""
                insert into ipd_covering_doctor_authorization_history
                    (id, authorization_id, organization_id, branch_id, admission_id,
                     doctor_profile_id, event_type, actor_user_id, valid_from, valid_until,
                     reason, recorded_at)
                values (?, ?, ?, ?, ?, ?, 'AUTHORIZED', ?, ?, ?, null, ?)
                """, UUID.randomUUID(), authorizationId, admission.getOrganizationId(),
                admission.getBranchId(), admissionId, request.doctorProfileId(), actor.userId(),
                Timestamp.from(request.validFrom()), Timestamp.from(request.validUntil()), Timestamp.from(now));
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "IPD_COVERING_DOCTOR_AUTHORIZED",
                "CoveringDoctorAuthorization", authorizationId).withPatient(admission.getPatientId()));
        return coveringAuthorizationResponse(admission, authorizationId);
    }

    @Transactional
    public CoveringDoctorAuthorizationResponse revokeCoveringDoctorAuthorization(
            UUID admissionId, UUID authorizationId, CoveringDoctorRevocationRequest request) {
        Admission admission = requireAdmissionForUpdate(admissionId);
        var actor = medicalClearanceAuthorization.requireTreatingDoctor(admission);
        if (request == null || request.reason() == null || request.reason().isBlank()) {
            throw new BusinessValidationException("COVERING_DOCTOR_REVOCATION_REASON_REQUIRED",
                    "A reason is required to revoke a covering authorization");
        }
        var rows = jdbc.queryForList("""
                select id, doctor_profile_id, valid_from, valid_until, revoked_at
                from ipd_covering_doctor_authorizations
                where id = ? and organization_id = ? and branch_id = ? and admission_id = ?
                for update
                """, authorizationId, admission.getOrganizationId(), admission.getBranchId(), admissionId);
        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("COVERING_DOCTOR_AUTHORIZATION_NOT_FOUND",
                    "Covering doctor authorization not found");
        }
        if (rows.getFirst().get("revoked_at") == null) {
            Instant now = Instant.now();
            String reason = request.reason().trim();
            jdbc.update("""
                    update ipd_covering_doctor_authorizations
                    set revoked_at = ?, revoked_by_user_id = ?, revocation_reason = ?, updated_at = ?
                    where id = ? and organization_id = ? and branch_id = ? and admission_id = ?
                    """, Timestamp.from(now), actor.userId(), reason, Timestamp.from(now), authorizationId,
                    admission.getOrganizationId(), admission.getBranchId(), admissionId);
            jdbc.update("""
                    insert into ipd_covering_doctor_authorization_history
                        (id, authorization_id, organization_id, branch_id, admission_id,
                         doctor_profile_id, event_type, actor_user_id, valid_from, valid_until,
                         reason, recorded_at)
                    values (?, ?, ?, ?, ?, ?, 'REVOKED', ?, ?, ?, ?, ?)
                    """, UUID.randomUUID(), authorizationId, admission.getOrganizationId(),
                    admission.getBranchId(), admissionId, rows.getFirst().get("doctor_profile_id"),
                    actor.userId(), rows.getFirst().get("valid_from"), rows.getFirst().get("valid_until"),
                    reason, Timestamp.from(now));
            auditService.record(AuditService.AuditEntry.of(
                    AUDIT_MODULE, "IPD_COVERING_DOCTOR_REVOKED",
                    "CoveringDoctorAuthorization", authorizationId).withPatient(admission.getPatientId()));
        }
        return coveringAuthorizationResponse(admission, authorizationId);
    }

    @Transactional
    public DischargeResponse finalize(UUID dischargeId) {
        authorizationService.requireAnyRole("HOSPITAL_ADMIN", "RECEPTIONIST");
        authorizationService.requirePermission("IPD_DISCHARGE");
        Discharge requested = repository.findById(dischargeId).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Discharge not found"));
        Admission admission = requireAdmissionForUpdate(requested.getAdmissionId());
        Discharge entity = repository.findActiveWorkflowForUpdate(admission.getId()).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Discharge not found"));
        if (!entity.getId().equals(dischargeId)) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Discharge not found");
        }
        if (FINALIZED_STATUS.equals(entity.getStatus())) {
            return DischargeMapper.toResponse(entity);
        }
        if (!DRAFT_STATUS.equals(entity.getStatus())) {
            throw new InvalidStateTransitionException("Discharge status transition is not allowed");
        }
        requireOpenAdmission(admission);
        if (entity.getEffectiveDischargeAt() == null) {
            throw new BusinessValidationException("EFFECTIVE_DISCHARGE_AT_REQUIRED",
                    "Discharge draft is missing its effective discharge time");
        }
        var assignment = bedAssignmentService.requireActiveAssignmentForDischarge(admission);
        if (entity.getEffectiveDischargeAt().isBefore(assignment.assignedAt())) {
            throw new BusinessValidationException("INVALID_EFFECTIVE_DISCHARGE_AT",
                    "The effective discharge time cannot precede the current bed assignment");
        }
        dischargeGate.finalization(admission.getId());

        Instant now = Instant.now();
        Instant effectiveDischargeAt = entity.getEffectiveDischargeAt();
        var actor = authorizationService.currentUser();
        entity.setStatus(FINALIZED_STATUS);
        entity.setFinalizedBy(actor.userId());
        entity.setFinalizedByName(jdbc.queryForObject("""
                select concat_ws(' ', first_name, middle_name, last_name)
                from users
                where id = ? and organization_id = ?
                """, String.class, actor.userId(), admission.getOrganizationId()));
        entity.setFinalizedByRole(String.join(", ", actor.roles().stream().sorted().toList()));
        entity.setFinalizedAt(now);
        entity.setUpdatedAt(now);
        admission.setStatus(DISCHARGED_STATUS);
        admission.setDischargeAt(effectiveDischargeAt);
        admission.setUpdatedAt(now);
        admissionRepository.save(admission);
        Discharge saved = repository.save(entity);
        if (bedAssignmentService.releaseActiveBedAt(
                admission.getId(), "DISCHARGE", effectiveDischargeAt).isEmpty()) {
            throw new ConflictException("NO_ACTIVE_BED_ASSIGNMENT",
                    "The active bed assignment changed before discharge could be finalized");
        }
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "DISCHARGE_FINALIZE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(admission.getPatientId()));
        return DischargeMapper.toResponse(saved);
    }

    private DischargeWorkflowResponse workflowResponse(Admission admission, Discharge discharge) {
        DischargeClearanceResponse medical = clearance(admission, "MEDICAL");
        IpdBillingService.DischargeSettlement settlement = billingService.dischargeSettlement(admission.getId());
        DischargeBillingResponse billing = new DischargeBillingResponse(
                settlement.billingClearanceStatus(),
                settlement.totalIpdBill(),
                settlement.totalPaid(),
                settlement.outstandingAmount(),
                settlement.paymentStatus(),
                settlement.settlementStatus(),
                settlement.reason(),
                settlement.totalPatientBill(),
                settlement.totalRefund(),
                settlement.advanceReceived(),
                settlement.unappliedAdvance(),
                settlement.departmentBalances(),
                settlement.outstandingInvoices());
        boolean settlementComplete = settlement.settled();
        boolean occupiedAssignment = Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists(
                    select 1 from bed_assignments a
                    join beds b on b.id = a.bed_id
                    where a.admission_id = ? and a.status = 'ACTIVE'
                      and a.assigned_at <= ?
                      and b.organization_id = ? and b.branch_id = ?
                      and b.active = true and b.status = 'OCCUPIED'
                )
                """, Boolean.class, admission.getId(),
                discharge.getEffectiveDischargeAt() == null ? null : Timestamp.from(discharge.getEffectiveDischargeAt()),
                admission.getOrganizationId(), admission.getBranchId()));
        List<String> blockers = new ArrayList<>();
        if (!"APPROVED".equals(medical.status())) blockers.add("IPD_MEDICAL_CLEARANCE_REQUIRED");
        if (!settlementComplete) blockers.add("IPD_BILLING_SETTLEMENT_REQUIRED");
        if (!occupiedAssignment) blockers.add("ACTIVE_OCCUPIED_BED_REQUIRED");
        if (!OPEN_ADMISSION_STATUSES.contains(admission.getStatus())) blockers.add("ADMISSION_NOT_ACTIVE");
        if (!"DRAFT".equals(discharge.getStatus())) blockers.add("DISCHARGE_NOT_DRAFT");
        return new DischargeWorkflowResponse(
                DischargeMapper.toResponse(discharge),
                admission.getStatus(),
                medical,
                billing,
                settlement.settlementStatus(),
                settlementComplete,
                blockers.isEmpty(),
                blockers);
    }

    private DischargeClearanceResponse clearance(Admission admission, String type) {
        var rows = jdbc.queryForList("""
                select c.status, c.cleared_by, c.cleared_at, c.notes,
                       concat_ws(' ', u.first_name, u.middle_name, u.last_name) as doctor_name,
                       d.authorization_type
                from discharge_clearances c
                left join users u on u.id = c.cleared_by
                left join lateral (
                    select authorization_type
                    from ipd_medical_clearance_decisions
                    where clearance_id = c.id and event_type in ('DECISION', 'LEGACY_DECISION')
                    order by decided_at desc, id desc
                    limit 1
                ) d on true
                where c.admission_id = ? and c.organization_id = ?
                  and c.branch_id = ? and c.clearance_type = ?
                """, admission.getId(), admission.getOrganizationId(), admission.getBranchId(), type);
        if (rows.isEmpty()) return new DischargeClearanceResponse(type, "PENDING", null, null, null);
        var row = rows.getFirst();
        String status = String.valueOf(row.get("status"));
        String authorizationType = (String) row.get("authorization_type");
        if ("CLEARED".equals(status)
                || ("APPROVED".equals(status) && (authorizationType == null
                    || "LEGACY_UNVERIFIED".equals(authorizationType)))) {
            status = "PENDING";
        }
        return new DischargeClearanceResponse(type, status,
                (UUID) row.get("cleared_by"), instant((Timestamp) row.get("cleared_at")),
                (String) row.get("notes"), (String) row.get("doctor_name"), authorizationType);
    }

    private List<MedicalClearanceDecisionHistoryResponse> decisionHistory(Admission admission) {
        return jdbc.query("""
                select d.id, d.event_type, d.decision, d.doctor_user_id,
                       concat_ws(' ', u.first_name, u.middle_name, u.last_name) as doctor_name,
                       d.authorization_type, d.decided_at, d.remarks,
                       d.covering_authorization_id, d.previous_decision_id
                from ipd_medical_clearance_decisions d
                left join users u on u.id = d.doctor_user_id
                where d.organization_id = ? and d.branch_id = ? and d.admission_id = ?
                order by d.decided_at, d.id
                """, (rs, row) -> new MedicalClearanceDecisionHistoryResponse(
                rs.getObject("id", UUID.class),
                rs.getString("event_type"),
                rs.getString("decision"),
                rs.getObject("doctor_user_id", UUID.class),
                rs.getString("doctor_name"),
                rs.getString("authorization_type"),
                instant(rs.getTimestamp("decided_at")),
                rs.getString("remarks"),
                rs.getObject("covering_authorization_id", UUID.class),
                rs.getObject("previous_decision_id", UUID.class)),
                admission.getOrganizationId(), admission.getBranchId(), admission.getId());
    }

    private List<CoveringDoctorAuthorizationResponse> coveringAuthorizationResponses(Admission admission) {
        return jdbc.query("""
                select ca.id, ca.doctor_profile_id,
                       concat_ws(' ', du.first_name, du.middle_name, du.last_name) as doctor_name,
                       ca.authorized_by_user_id,
                       concat_ws(' ', au.first_name, au.middle_name, au.last_name) as authorized_by_name,
                       ca.authorized_at, ca.valid_from, ca.valid_until, ca.revoked_at,
                       ca.revoked_by_user_id,
                       concat_ws(' ', ru.first_name, ru.middle_name, ru.last_name) as revoked_by_name,
                       ca.revocation_reason
                from ipd_covering_doctor_authorizations ca
                join doctor_profiles dp on dp.id = ca.doctor_profile_id
                join users du on du.id = dp.user_id
                join users au on au.id = ca.authorized_by_user_id
                left join users ru on ru.id = ca.revoked_by_user_id
                where ca.organization_id = ? and ca.branch_id = ? and ca.admission_id = ?
                order by ca.authorized_at desc, ca.id
                """, (rs, row) -> coveringAuthorizationResponse(rs), admission.getOrganizationId(),
                admission.getBranchId(), admission.getId());
    }

    private CoveringDoctorAuthorizationResponse coveringAuthorizationResponse(
            Admission admission, UUID authorizationId) {
        return jdbc.query("""
                select ca.id, ca.doctor_profile_id,
                       concat_ws(' ', du.first_name, du.middle_name, du.last_name) as doctor_name,
                       ca.authorized_by_user_id,
                       concat_ws(' ', au.first_name, au.middle_name, au.last_name) as authorized_by_name,
                       ca.authorized_at, ca.valid_from, ca.valid_until, ca.revoked_at,
                       ca.revoked_by_user_id,
                       concat_ws(' ', ru.first_name, ru.middle_name, ru.last_name) as revoked_by_name,
                       ca.revocation_reason
                from ipd_covering_doctor_authorizations ca
                join doctor_profiles dp on dp.id = ca.doctor_profile_id
                join users du on du.id = dp.user_id
                join users au on au.id = ca.authorized_by_user_id
                left join users ru on ru.id = ca.revoked_by_user_id
                where ca.organization_id = ? and ca.branch_id = ?
                  and ca.admission_id = ? and ca.id = ?
                """, rs -> rs.next() ? coveringAuthorizationResponse(rs) : null,
                admission.getOrganizationId(), admission.getBranchId(), admission.getId(), authorizationId);
    }

    private static CoveringDoctorAuthorizationResponse coveringAuthorizationResponse(
            java.sql.ResultSet rs) throws java.sql.SQLException {
        Instant now = Instant.now();
        Instant revokedAt = instant(rs.getTimestamp("revoked_at"));
        Instant validFrom = instant(rs.getTimestamp("valid_from"));
        Instant validUntil = instant(rs.getTimestamp("valid_until"));
        return new CoveringDoctorAuthorizationResponse(
                rs.getObject("id", UUID.class),
                rs.getObject("doctor_profile_id", UUID.class),
                rs.getString("doctor_name"),
                rs.getObject("authorized_by_user_id", UUID.class),
                rs.getString("authorized_by_name"),
                instant(rs.getTimestamp("authorized_at")),
                validFrom,
                validUntil,
                revokedAt,
                rs.getObject("revoked_by_user_id", UUID.class),
                rs.getString("revoked_by_name"),
                rs.getString("revocation_reason"),
                revokedAt == null && validFrom != null && !validFrom.isAfter(now)
                        && validUntil != null && validUntil.isAfter(now));
    }

    private UUID latestMedicalDecisionId(Admission admission) {
        List<UUID> ids = jdbc.query("""
                select id from ipd_medical_clearance_decisions
                where organization_id = ? and branch_id = ? and admission_id = ?
                  and event_type in ('DECISION', 'LEGACY_DECISION') and decision is not null
                order by decided_at desc, id desc
                limit 1
                """, (rs, row) -> rs.getObject("id", UUID.class),
                admission.getOrganizationId(), admission.getBranchId(), admission.getId());
        return ids.isEmpty() ? null : ids.getFirst();
    }

    private void ensurePendingClearances(Admission admission, Instant now) {
        for (String type : List.of("MEDICAL")) {
            var rows = jdbc.queryForList("""
                    select id, status, organization_id, branch_id, clearance_type from discharge_clearances
                    where admission_id = ? for update
                    """, admission.getId());
            Object existingId = null;
            String existingStatus = null;
            for (var row : rows) {
                if (!Objects.equals(row.get("organization_id"), admission.getOrganizationId())
                        || !Objects.equals(row.get("branch_id"), admission.getBranchId())) {
                    throw new AuthorizationException("CLEARANCE_SCOPE_MISMATCH",
                            "Existing clearance scope does not match the admission");
                }
                if (type.equals(row.get("clearance_type"))) {
                    existingId = row.get("id");
                    existingStatus = String.valueOf(row.get("status"));
                    break;
                }
            }
            UUID clearanceId;
            if (existingId == null) {
                clearanceId = UUID.randomUUID();
                jdbc.update("""
                        insert into discharge_clearances
                            (id, organization_id, branch_id, admission_id, clearance_type, status, created_at, updated_at)
                        values (?, ?, ?, ?, ?, 'PENDING', ?, ?)
                        """, clearanceId, admission.getOrganizationId(), admission.getBranchId(),
                        admission.getId(), type, Timestamp.from(now), Timestamp.from(now));
            } else {
                clearanceId = (UUID) existingId;
                if (!"PENDING".equals(existingStatus)) {
                    jdbc.update("""
                            update discharge_clearances
                            set status = 'PENDING', cleared_by = null, cleared_at = null, notes = null, updated_at = ?
                            where id = ?
                            """, Timestamp.from(now), clearanceId);
                }
            }
            if (existingId == null || !"PENDING".equals(existingStatus)) {
                recordClearanceHistory(clearanceId, admission.getOrganizationId(), admission.getBranchId(),
                        admission.getId(), type, "PENDING", null, null, now);
            }
        }
    }

    private void recordClearanceHistory(UUID clearanceId, UUID organizationId, UUID branchId,
                                        UUID admissionId, String type, String status,
                                        UUID actorId, String reason, Instant recordedAt) {
        jdbc.update("""
                insert into discharge_clearance_history
                    (id, clearance_id, organization_id, branch_id, admission_id, clearance_type,
                     status, actor_id, reason, recorded_at)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), clearanceId, organizationId, branchId, admissionId,
                type, status, actorId, reason, Timestamp.from(recordedAt));
    }

    private void requireMedicalClearanceType(String type) {
        if (!"MEDICAL".equals(type)) {
            throw new BusinessValidationException("IPD_BILLING_CLEARANCE_AUTOMATIC",
                    "Billing clearance is calculated automatically from verified payment and settlement records");
        }
    }

    private String normalizeClearanceType(String value) {
        String type = value == null ? "" : value.trim().toUpperCase();
        if (!Set.of("MEDICAL", "BILLING").contains(type)) {
            throw new BusinessValidationException("INVALID_CLEARANCE_TYPE",
                    "Clearance type must be MEDICAL or BILLING");
        }
        return type;
    }

    private Admission requireAdmission(UUID admissionId) {
        UUID organizationId = authorizationService.requireOrganizationId();
        Admission admission = admissionRepository.findByIdAndOrganizationId(admissionId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        ADMISSION_NOT_FOUND_CODE, "Admission not found"));
        requireBranchScope(admission);
        return admission;
    }

    private Admission requireAdmissionForUpdate(UUID admissionId) {
        bedAssignmentService.lockAdmissionForLifecycle(admissionId);
        UUID organizationId = authorizationService.requireOrganizationId();
        Admission admission = admissionRepository.findForUpdateByIdAndOrganizationId(admissionId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        ADMISSION_NOT_FOUND_CODE, "Admission not found"));
        requireBranchScope(admission);
        return admission;
    }

    private void requireBranchScope(Admission admission) {
        if (!Objects.equals(admission.getBranchId(), authorizationService.requireBranchId())) {
            throw new ResourceNotFoundException(ADMISSION_NOT_FOUND_CODE, "Admission not found");
        }
    }

    private void requireOpenAdmission(Admission admission) {
        if (admission.getStatus() == null || !OPEN_ADMISSION_STATUSES.contains(admission.getStatus())
                || admission.getDischargeAt() != null) {
            throw new ConflictException(INVALID_ADMISSION_STATE_CODE,
                    "A discharge can only be processed for an active admission");
        }
    }

    private void requireViewAccess() {
        if (!authorizationService.hasRole("HOSPITAL_OWNER")) {
            authorizationService.requireAnyPermission("RECEP_ADMISSION_VIEW", "IPD_ADMISSION_VIEW", "IPD_DISCHARGE");
        }
    }

    private Discharge requireDischargeByAdmission(UUID admissionId) {
        return repository.findFirstByAdmissionIdOrderByCreatedAtDesc(admissionId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Discharge not found"));
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
