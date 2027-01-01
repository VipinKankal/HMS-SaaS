package com.hms.modules.opd.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.response.PageResponse;
import com.hms.modules.opd.dto.request.OpdVisitRequest;
import com.hms.modules.opd.dto.response.OpdVisitResponse;
import com.hms.modules.opd.entity.OpdVisit;
import com.hms.modules.opd.mapper.OpdVisitMapper;
import com.hms.modules.opd.policy.OpdVisitStatusTransitionPolicy;
import com.hms.modules.opd.repository.OpdVisitRepository;
import com.hms.modules.opd.repository.OpdVisitSpecifications;

@Service
public class OpdVisitService {

    private static final String NOT_FOUND_CODE = "OPD_VISIT_NOT_FOUND";
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final OpdVisitRepository repository;
    private final NumberingService numberingService;
    private final OpdVisitStatusTransitionPolicy statusTransitionPolicy;
    private final com.hms.security.AuthorizationService authorization;
    private final com.hms.modules.audit.service.AuditService audit;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    public OpdVisitService(OpdVisitRepository repository, NumberingService numberingService,
            OpdVisitStatusTransitionPolicy statusTransitionPolicy,
            com.hms.security.AuthorizationService authorization,
            com.hms.modules.audit.service.AuditService audit, org.springframework.jdbc.core.JdbcTemplate jdbc) {
        this.repository = repository;
        this.numberingService = numberingService;
        this.statusTransitionPolicy = statusTransitionPolicy;
        this.authorization = authorization;
        this.audit = audit;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public PageResponse<OpdVisitResponse> list(UUID patientId, UUID doctorId, String status, Instant visitDate,
            Instant from, Instant to, int page, int size) {
        PageRequest pageRequest = PageRequest.of(
                Math.max(page, 0),
                normalizedSize(size),
                Sort.by(Sort.Direction.DESC, "createdAt"));

        authorization.requirePermission("OPD_VIEW");
        UUID scopedDoctorId = doctorId;
        if (authorization.hasRole("DOCTOR")) {
            scopedDoctorId = authorization.currentUserId();
        }
        var criteria = OpdVisitSpecifications.search(authorization.requireOrganizationId(),
                authorization.requireBranchId(), patientId, scopedDoctorId, status,
                from == null ? visitDate : from, to);
        Page<OpdVisit> results = repository.findAll(criteria, pageRequest);
        return PageResponse.from(results, OpdVisitMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public OpdVisitResponse get(UUID id) {
        authorization.requirePermission("OPD_VIEW");
        return OpdVisitMapper.toResponse(require(id));
    }

    @Transactional
    public OpdVisitResponse create(OpdVisitRequest request) {
        authorization.requirePermission("OPD_CREATE");
        return createCheckedInAppointmentVisit(request);
    }

    /**
     * Creates the canonical queue/token visit for an already-authorized appointment
     * check-in.
     */
    @Transactional
    public OpdVisitResponse createCheckedInAppointmentVisit(OpdVisitRequest request) {
        UUID org = authorization.requireOrganizationId(), branch = authorization.requireBranchId();
        validatePatient(request.patientId(), org);
        validateReferences(request, org);
        if (request.status() != null && !request.status().isBlank()
                && !java.util.Set.of("REGISTERED", "WAITING").contains(request.status()))
            throw new com.hms.common.exception.BusinessValidationException("OPD_STATUS_INVALID",
                    "Use lifecycle endpoints to change visit status");
        if (request.appointmentId() != null) {
            jdbc.execute("select pg_advisory_xact_lock(hashtextextended('opd-appointment:" + request.appointmentId()
                    + "',0))");
            Integer matches = jdbc.queryForObject(
                    "select count(*) from appointments where id=? and organization_id=? and branch_id=? and patient_id=? and status in ('BOOKED','SCHEDULED','CONFIRMED','CHECKED_IN','WAITING','IN_CONSULTATION','IN_PROGRESS')",
                    Integer.class, request.appointmentId(), org, branch, request.patientId());
            if (!Integer.valueOf(1).equals(matches))
                throw new ResourceNotFoundException("APPOINTMENT_NOT_FOUND", "Appointment not found or unavailable");
            var existing = repository.findByAppointmentId(request.appointmentId());
            if (existing.isPresent())
                return OpdVisitMapper.toResponse(existing.get());
        }
        OpdVisit entity = new OpdVisit();
        OpdVisitMapper.apply(entity, request);
        entity.setOrganizationId(org);
        entity.setBranchId(branch);
        Instant now = Instant.now();
        if (entity.getVisitNumber() == null || entity.getVisitNumber().isBlank()) {
            String visitNumber = numberingService.next("OPD_VISIT", entity.getOrganizationId(),
                    entity.getBranchId(), "OPD");
            entity.setVisitNumber(visitNumber);
        }
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(request.appointmentId() == null ? "WAITING" : "REGISTERED");
        }
        if (entity.getCheckInAt() == null) {
            entity.setCheckInAt(now);
        }
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        if (request.appointmentId() != null)
            jdbc.update("update appointments set status=case when status in "
                    + "('WAITING','IN_CONSULTATION','IN_PROGRESS') then status else 'CHECKED_IN' end, "
                    + "updated_at=now() where id=?",
                    request.appointmentId());
        OpdVisit saved = repository.save(entity);
        audit.record(com.hms.modules.audit.service.AuditService.AuditEntry
                .of("OPD", "OPD_CREATED", "OpdVisit", saved.getId()).withPatient(saved.getPatientId()));
        return OpdVisitMapper.toResponse(saved);
    }

    @Transactional
    public OpdVisitResponse update(UUID id, OpdVisitRequest request) {
        authorization.requirePermission("OPD_UPDATE");
        OpdVisit entity = requireLocked(id);
        if (!java.util.Set.of("REGISTERED", "WAITING").contains(entity.getStatus()))
            throw new com.hms.common.exception.InvalidStateTransitionException("Started visits cannot be reassigned");
        if (!entity.getPatientId().equals(request.patientId())
                || !java.util.Objects.equals(entity.getAppointmentId(), request.appointmentId()))
            throw new com.hms.common.exception.BusinessValidationException("OPD_IDENTITY_IMMUTABLE",
                    "Visit patient and appointment cannot be changed");
        validateReferences(request, entity.getOrganizationId());
        entity.setDoctorId(request.doctorId());
        entity.setDepartmentId(request.departmentId());
        entity.setVisitTypeId(request.visitTypeId());
        entity.setUpdatedAt(Instant.now());
        audit.record(com.hms.modules.audit.service.AuditService.AuditEntry.of("OPD", "OPD_UPDATED", "OpdVisit", id)
                .withPatient(entity.getPatientId()));
        return OpdVisitMapper.toResponse(repository.save(entity));
    }

    @Transactional
    public OpdVisitResponse updateStatus(UUID id, String requestedStatus) {
        authorization.requirePermission("COMPLETED".equals(requestedStatus) ? "CONSULTATION_COMPLETE" : "OPD_UPDATE");
        OpdVisit entity = requireLocked(id);
        statusTransitionPolicy.validate(entity.getStatus(), requestedStatus);
        String newStatus = requestedStatus;
        Instant now = Instant.now();
        if ("IN_CONSULTATION".equals(newStatus) && entity.getConsultationStartedAt() == null) {
            entity.setConsultationStartedAt(now);
        }
        if ("COMPLETED".equals(newStatus) && entity.getCompletedAt() == null) {
            entity.setCompletedAt(now);
        }
        entity.setStatus(newStatus);
        entity.setUpdatedAt(now);
        audit.record(com.hms.modules.audit.service.AuditService.AuditEntry
                .of("OPD", "OPD_STATUS_CHANGED", "OpdVisit", id).withPatient(entity.getPatientId()));
        return OpdVisitMapper.toResponse(repository.save(entity));
    }

    @Transactional
    public OpdVisitResponse startFromDoctorWorkflow(UUID id) {
        authorization.requireRole("DOCTOR");
        authorization.requirePermission("CONSULTATION_CREATE");
        OpdVisit entity = requireLocked(id);
        statusTransitionPolicy.validate(entity.getStatus(), "IN_CONSULTATION");
        if (entity.getConsultationStartedAt() == null) {
            entity.setConsultationStartedAt(Instant.now());
        }
        entity.setStatus("IN_CONSULTATION");
        entity.setUpdatedAt(Instant.now());
        audit.record(com.hms.modules.audit.service.AuditService.AuditEntry
                .of("OPD", "OPD_STATUS_CHANGED", "OpdVisit", id).withPatient(entity.getPatientId()));
        return OpdVisitMapper.toResponse(repository.save(entity));
    }

    private OpdVisit require(UUID id) {
        OpdVisit entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "OPD visit not found"));
        requireScope(entity);
        return entity;
    }

    private OpdVisit requireLocked(UUID id) {
        OpdVisit entity = repository.findForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "OPD visit not found"));
        requireScope(entity);
        return entity;
    }

    private void requireScope(OpdVisit entity) {
        if (!authorization.requireOrganizationId().equals(entity.getOrganizationId())
                || !authorization.requireBranchId().equals(entity.getBranchId())
                || (authorization.hasRole("DOCTOR")
                    && !authorization.currentUserId().equals(entity.getDoctorId())))
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "OPD visit not found");
    }

    private void validatePatient(UUID id, UUID org) {
        if (!Integer.valueOf(1)
                .equals(jdbc.queryForObject(
                        "select count(*) from patients where id=? and organization_id=? and status='ACTIVE'",
                        Integer.class, id, org)))
            throw new ResourceNotFoundException("PATIENT_NOT_FOUND", "Patient not found");
    }

    private void validateReferences(OpdVisitRequest request, UUID organization) {
        if (authorization.hasRole("DOCTOR")
                && !authorization.currentUserId().equals(request.doctorId())) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "OPD visit not found");
        }
        if (request.doctorId() != null)
            requireReference("users", request.doctorId(), organization, "DOCTOR_NOT_FOUND");
        if (request.departmentId() != null)
            requireReference("departments", request.departmentId(), organization, "DEPARTMENT_NOT_FOUND");
        if (request.visitTypeId() != null)
            requireReference("visit_types", request.visitTypeId(), organization, "VISIT_TYPE_NOT_FOUND");
    }

    private void requireReference(String table, UUID id, UUID organization, String code) {
        // Table names are internal constants; all request values remain bound
        // parameters.
        Integer matches = jdbc.queryForObject("select count(*) from " + table
                + " where id=? and organization_id=? and status='ACTIVE'", Integer.class, id, organization);
        if (!Integer.valueOf(1).equals(matches))
            throw new ResourceNotFoundException(code, "Active reference not found");
    }

    private static int normalizedSize(int size) {
        if (size <= 0) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(size, MAX_PAGE_SIZE);
    }
}
