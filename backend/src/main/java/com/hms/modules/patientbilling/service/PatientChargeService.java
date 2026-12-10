package com.hms.modules.patientbilling.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.master.entity.ServiceMaster;
import com.hms.modules.master.repository.ServiceMasterRepository;
import com.hms.modules.patientbilling.dto.request.PatientChargeRequest;
import com.hms.modules.patientbilling.dto.response.PatientChargeResponse;
import com.hms.modules.patientbilling.entity.PatientCharge;
import com.hms.modules.patientbilling.mapper.PatientChargeMapper;
import com.hms.modules.patientbilling.repository.PatientChargeRepository;
import com.hms.modules.appointment.service.FollowUpEligibilityService;
import com.hms.modules.patient.repository.PatientRepository;

@Service
public class PatientChargeService {

    private static final String NOT_FOUND_CODE = "PATIENT_CHARGE_NOT_FOUND";
    private static final String SERVICE_NOT_FOUND_CODE = "SERVICE_MASTER_NOT_FOUND";
    private static final String AUDIT_MODULE = "BILLING";
    private static final String AUDIT_ENTITY_TYPE = "PatientCharge";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final int DECIMAL_SCALE = 4;

    private final PatientChargeRepository repository;
    private final PatientRepository patientRepository;
    private final ServiceMasterRepository serviceMasterRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final JdbcTemplate consultationJdbc;
    private final FollowUpEligibilityService followUpEligibility;

    public PatientChargeService(PatientChargeRepository repository,
            PatientRepository patientRepository,
            ServiceMasterRepository serviceMasterRepository,
            AuthorizationService authorizationService,
            AuditService auditService,
            JdbcTemplate consultationJdbc,
            FollowUpEligibilityService followUpEligibility) {
        this.repository = repository;
        this.patientRepository = patientRepository;
        this.serviceMasterRepository = serviceMasterRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.consultationJdbc = consultationJdbc;
        this.followUpEligibility = followUpEligibility;
    }

    @Transactional
    public PatientChargeResponse create(PatientChargeRequest request) {
        authorizationService.requirePermission("PATIENT_CHARGE_CREATE");
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        boolean superAdmin = authorizationService.hasRole("SUPER_ADMIN");
        if (!superAdmin && patientRepository.findByIdAndOrganizationIdAndBranchId(
                request.patientId(), organizationId, branchId).isEmpty()) {
            throw new ResourceNotFoundException("PATIENT_NOT_FOUND", "Patient not found");
        }
        ServiceMaster service = serviceMasterRepository.findById(request.serviceId())
                .orElseThrow(() -> new ResourceNotFoundException(SERVICE_NOT_FOUND_CODE, "Service master not found"));
        if ("IPD_LOCKED".equals(service.getServiceType()))
            throw new BusinessValidationException("IPD_LOCKED_CHARGE_REQUIRED",
                    "Use the authorized admission billing workflow for locked IPD charges");
        if (request.admissionId() != null && Boolean.TRUE.equals(consultationJdbc.queryForObject(
                "select exists(select 1 from ipd_package_activations where admission_id=?)", Boolean.class,
                request.admissionId())))
            throw new BusinessValidationException("IPD_PACKAGE_SOURCE_REQUIRED",
                    "Package extras require clinical-source billing so included services cannot be charged twice");
        authorizationService.requireOrganizationMatch(service.getOrganizationId());
        if (!superAdmin && service.getBranchId() != null && !branchId.equals(service.getBranchId())) {
            throw new ResourceNotFoundException(SERVICE_NOT_FOUND_CODE, "Service master not found");
        }
        if (java.util.Set.of("LAB_TEST", "LABORATORY", "LAB_PACKAGE").contains(
                service.getServiceType() == null ? "" : service.getServiceType().toUpperCase(java.util.Locale.ROOT)))
            throw new BusinessValidationException("LABORATORY_ORDER_REQUIRED",
                    "Create laboratory charges through the laboratory order billing workflow");
        if (java.util.Set.of("RADIOLOGY", "RADIOLOGY_PROCEDURE", "IMAGING")
                .contains(service.getServiceType() == null ? ""
                        : service.getServiceType().toUpperCase(java.util.Locale.ROOT)))
            throw new BusinessValidationException("RADIOLOGY_ORDER_REQUIRED",
                    "Create imaging charges through the radiology order billing workflow");

        BigDecimal consultationSnapshot = null;
        if (java.util.Set.of("CONSULTATION", "DOCTOR_CONSULTATION", "DOCTOR_FEE")
                .contains(service.getServiceType() == null ? ""
                        : service.getServiceType().toUpperCase(java.util.Locale.ROOT))) {
            if (request.opdVisitId() == null || request.quantity().compareTo(BigDecimal.ONE) != 0)
                throw new BusinessValidationException("CONSULTATION_VISIT_REQUIRED",
                        "Consultation charges require an OPD visit and quantity 1");
            consultationJdbc.queryForObject("select pg_advisory_xact_lock(hashtextextended(?,0))", Object.class,
                    "consultation-charge:" + organizationId + ":" + request.opdVisitId());
            var snapshots = consultationJdbc.queryForList("""
                    select a.consultation_fee_snapshot,a.consultation_fee_type,a.follow_up_original_consultation_id,
                    a.doctor_id,v.check_in_at from opd_visits v join appointments a on a.id=v.appointment_id
                    where v.id=? and v.organization_id=? and v.branch_id=? and v.patient_id=?
                    and a.organization_id=v.organization_id and a.branch_id=v.branch_id and a.patient_id=v.patient_id
                    and a.status not in ('CANCELLED','NO_SHOW')
                    """, request.opdVisitId(), organizationId, branchId, request.patientId());
            if (snapshots.isEmpty())
                throw new BusinessValidationException("CONSULTATION_APPOINTMENT_REQUIRED",
                        "A valid booked appointment is required for this consultation charge");
            consultationSnapshot = (BigDecimal) snapshots.getFirst().get("consultation_fee_snapshot");
            if (consultationSnapshot == null)
                throw new BusinessValidationException("CONSULTATION_SNAPSHOT_REQUIRED",
                        "This appointment has no validated fee snapshot");
            var existing = consultationJdbc.query("""
                    select c.id from patient_charges c join service_masters s on s.id=c.service_id
                    where c.organization_id=? and c.branch_id=? and c.opd_visit_id=?
                    and upper(s.service_type) in ('CONSULTATION','DOCTOR_CONSULTATION','DOCTOR_FEE')
                    and c.status in ('ACTIVE','BILLED') order by c.created_at limit 1
                    """, (rs, n) -> rs.getObject(1, UUID.class), organizationId, branchId, request.opdVisitId());
            if (!existing.isEmpty())
                return PatientChargeMapper.toResponse(require(existing.getFirst()));
            if ("FOLLOW_UP".equals(snapshots.getFirst().get("consultation_fee_type"))) {
                var snapshot = snapshots.getFirst();
                var eligibility = followUpEligibility.evaluate(request.patientId(), (UUID) snapshot.get("doctor_id"),
                        snapshot.get("check_in_at") == null ? Instant.now()
                                : ((java.sql.Timestamp) snapshot.get("check_in_at")).toInstant());
                if (!eligibility.eligible() || !java.util.Objects.equals(eligibility.originalConsultationId(),
                        snapshot.get("follow_up_original_consultation_id")))
                    throw new BusinessValidationException("FOLLOW_UP_ELIGIBILITY_CHANGED",
                            "Follow-up eligibility must be revalidated before billing; the historical snapshot was preserved");
            }
        }

        PatientCharge entity = new PatientCharge();
        entity.setOrganizationId(organizationId);
        entity.setBranchId(branchId);
        entity.setPatientId(request.patientId());
        entity.setServiceId(request.serviceId());
        entity.setOpdVisitId(request.opdVisitId());
        entity.setAdmissionId(request.admissionId());
        entity.setQuantity(request.quantity());
        BigDecimal unitPrice = consultationSnapshot != null ? consultationSnapshot
                : service.getDefaultPrice() == null ? BigDecimal.ZERO : service.getDefaultPrice();
        entity.setUnitPrice(unitPrice);
        entity.setGrossAmount(unitPrice.multiply(request.quantity()).setScale(DECIMAL_SCALE, RoundingMode.HALF_UP));
        entity.setStatus(STATUS_ACTIVE);
        entity.setCreatedBy(authorizationService.currentUserId());
        Instant now = Instant.now();
        entity.setChargeDate(now);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        PatientCharge saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_CHARGE_CREATE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId()));
        return PatientChargeMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<PatientChargeResponse> list(UUID patientId, String status, int page, int size) {
        authorizationService.requirePermission("PATIENT_BILL_VIEW");
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "chargeDate"));
        Page<PatientCharge> results = authorizationService.hasRole("SUPER_ADMIN")
                ? repository.search(patientId, status, branchId, pageRequest)
                : repository.searchForTenant(organizationId, patientId, status, branchId, pageRequest);
        return PageResponse.from(results, PatientChargeMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PatientChargeResponse get(UUID id) {
        authorizationService.requirePermission("PATIENT_BILL_VIEW");
        PatientCharge charge;
        if (authorizationService.hasRole("SUPER_ADMIN")) {
            charge = require(id);
            authorizationService.requireOrganizationMatch(charge.getOrganizationId());
        } else {
            UUID organizationId = authorizationService.requireOrganizationId();
            var scopedCharge = authorizationService.hasRole("HOSPITAL_OWNER")
                    ? repository.findByIdAndOrganizationId(id, organizationId)
                    : repository.findByIdAndOrganizationIdAndBranchId(
                            id, organizationId, authorizationService.requireBranchId());
            charge = scopedCharge.orElseThrow(() ->
                    new ResourceNotFoundException(NOT_FOUND_CODE, "Patient charge not found"));
        }
        return PatientChargeMapper.toResponse(charge);
    }

    private PatientCharge require(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Patient charge not found"));
    }
}
