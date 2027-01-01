package com.hms.modules.appointment.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.List;
import java.util.HashMap;
import java.util.ArrayList;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

import com.hms.modules.appointment.dto.request.AppointmentRequest;
import com.hms.modules.appointment.dto.response.AppointmentResponse;
import com.hms.modules.appointment.dto.response.AppointmentBookingContextResponse;
import com.hms.modules.appointment.dto.response.ConsultationFeeResponse;
import com.hms.modules.appointment.policy.AppointmentPaymentStatusPolicy;
import com.hms.modules.appointment.entity.Appointment;
import com.hms.modules.appointment.mapper.AppointmentMapper;
import com.hms.modules.appointment.repository.AppointmentRepository;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.InvalidStateTransitionException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.doctor.service.DoctorAvailabilityService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.doctor.entity.DoctorFee;
import com.hms.modules.doctor.repository.DoctorFeeRepository;
import com.hms.modules.patient.entity.Patient;

@Service
public class AppointmentService {

    private static final String NOT_FOUND_CODE = "APPOINTMENT_NOT_FOUND";
    private static final Set<String> SUPPORTED_CONSULTATION_MODES =
            Set.of("Hospital Visit", "Online Consultation");

    private final AppointmentRepository repository;
    private final AuthorizationService authorizationService;
    private final NumberingService numberingService;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    private final com.hms.modules.audit.service.AuditService audit;
    private final DoctorFeeRepository doctorFeeRepository;
    private final com.hms.modules.opd.service.OpdVisitService opdVisitService;
    private final AppointmentBillingService appointmentBillingService;
    private com.hms.modules.pricing.service.DoctorConsultationPricing consultationPricing;
    private FollowUpEligibilityService followUpEligibility;

    public AppointmentService(AppointmentRepository repository,
            AuthorizationService authorizationService,
            NumberingService numberingService,
            DoctorAvailabilityService availabilityService,
            org.springframework.jdbc.core.JdbcTemplate jdbc,
            com.hms.modules.audit.service.AuditService audit,
            DoctorFeeRepository doctorFeeRepository,
            com.hms.modules.opd.service.OpdVisitService opdVisitService,
            AppointmentBillingService appointmentBillingService,
            com.hms.modules.pricing.service.DoctorConsultationPricing consultationPricing,
            FollowUpEligibilityService followUpEligibility) {
        this.repository = repository;
        this.authorizationService = authorizationService;
        this.numberingService = numberingService;
        this.jdbc = jdbc;
        this.audit = audit;
        this.doctorFeeRepository = doctorFeeRepository;
        this.opdVisitService = opdVisitService;
        this.appointmentBillingService = appointmentBillingService;
        this.consultationPricing = consultationPricing;
        this.followUpEligibility = followUpEligibility;
    }

    /**
     * Lets a receptionist display the fee while booking, without granting
     * access to the doctor-fee administration endpoints.
     */
    @Transactional(readOnly = true)
    public ConsultationFeeResponse consultationFee(UUID doctorId, UUID appointmentTypeId) {
        return consultationFee(doctorId, appointmentTypeId, null, Instant.now());
    }

    @Transactional(readOnly = true)
    public ConsultationFeeResponse consultationFee(UUID doctorId, UUID appointmentTypeId, UUID patientId,
            Instant scheduledAt) {
        authorizationService.requirePermission("APPOINTMENT_CREATE");
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        Integer doctorCount = jdbc.queryForObject(
                "select count(*) from doctor_profiles d join users u on u.id=d.user_id "
                        + "join user_branches ub on ub.user_id=u.id and ub.organization_id=u.organization_id "
                        + "where d.id=? and u.organization_id=? and ub.branch_id=? and ub.status='ACTIVE' "
                        + "and d.status='ACTIVE'",
                Integer.class, doctorId, organizationId, branchId);
        Integer typeCount = jdbc.queryForObject(
                "select count(*) from appointment_types where id=? and organization_id=? "
                        + "and (branch_id is null or branch_id=?) and status='ACTIVE'",
                Integer.class, appointmentTypeId, organizationId, branchId);
        if (!Integer.valueOf(1).equals(doctorCount) || !Integer.valueOf(1).equals(typeCount)) {
            throw new ResourceNotFoundException("APPOINTMENT_REFERENCE_NOT_FOUND", "Appointment reference not found");
        }
        if (consultationPricing != null) {
            Instant effectiveAt = scheduledAt == null ? Instant.now() : scheduledAt;
            var paired = consultationPricing.resolve(organizationId, doctorId, branchId, effectiveAt);
            if (paired != null) {
                var eligibility = followUpEligibility.evaluate(patientId, doctorId, effectiveAt);
                String selectedType = selectedConsultationFeeType(appointmentTypeId,
                        eligibility.eligible() ? "FOLLOW_UP" : "NEW");
                if ("FOLLOW_UP".equals(selectedType) && !eligibility.eligible()) {
                    throw new com.hms.common.exception.BusinessValidationException(
                            "FOLLOW_UP_NOT_ELIGIBLE",
                            "This patient is not eligible for a follow-up consultation; choose a new consultation");
                }
                UUID selectedVersion = "FOLLOW_UP".equals(selectedType)
                        ? paired.followUpVersionId() : paired.newVersionId();
                java.math.BigDecimal selectedFee = "FOLLOW_UP".equals(selectedType)
                        ? paired.followUpFee() : paired.newFee();
                if (selectedVersion == null || selectedFee == null) {
                    throw new ResourceNotFoundException("DOCTOR_FEE_NOT_CONFIGURED",
                            "The applicable consultation fee is not effective for the appointment date");
                }
                return new ConsultationFeeResponse(doctorId, branchId, appointmentTypeId, selectedVersion,
                        selectedFee, "INR", eligibility, selectedType,
                        "FOLLOW_UP".equals(selectedType) ? paired.followUpValidityDays() : null,
                        eligibility.eligibilityExpiresOn(), true);
            }
            throw new ResourceNotFoundException("DOCTOR_FEE_NOT_CONFIGURED",
                    "Consultation and follow-up fees are pending owner setup for this doctor");
        }
        Instant effectiveAt = scheduledAt == null ? Instant.now() : scheduledAt;
        DoctorFee fee = doctorFeeRepository.findCurrentForReception(
                doctorId, branchId, appointmentTypeId, effectiveAt, PageRequests.of(0, 1))
                .stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("DOCTOR_FEE_NOT_CONFIGURED",
                        "No active consultation fee is configured for this doctor in this branch"));
        return new ConsultationFeeResponse(doctorId, branchId, appointmentTypeId, fee.getId(),
                fee.getFee(), fee.getCurrencyCode());
    }

    @Transactional(readOnly = true)
    public ConsultationFeeResponse consultationFeeForLocalDateTime(UUID doctorId, UUID appointmentTypeId,
            UUID patientId, LocalDate appointmentDate, LocalTime appointmentTime) {
        UUID branchId = authorizationService.requireBranchId();
        Instant scheduledAt = toBranchInstant(appointmentDate, appointmentTime, branchId, false);
        return consultationFee(doctorId, appointmentTypeId, patientId, scheduledAt);
    }

    @Transactional(readOnly = true)
    public AppointmentBookingContextResponse bookingContext() {
        if (!authorizationService.hasPermission("APPOINTMENT_CREATE")
                && !authorizationService.hasPermission("APPOINTMENT_VIEW")) {
            authorizationService.requirePermission("APPOINTMENT_CREATE");
        }
        ZoneId zone = branchZone(authorizationService.requireBranchId());
        var now = Instant.now().atZone(zone);
        return new AppointmentBookingContextResponse(zone.getId(), now.toLocalDate(),
                now.toLocalTime().withSecond(0).withNano(0));
    }

    @Transactional(readOnly = true)
    public java.util.List<com.hms.modules.appointment.dto.response.AvailableAppointmentSlotResponse> availableSlots(
            UUID doctorId, UUID departmentId, LocalDate date, int durationMinutes) {
        authorizationService.requirePermission("APPOINTMENT_CREATE");
        UUID org = authorizationService.requireOrganizationId();
        UUID branch = authorizationService.requireBranchId();
        if (durationMinutes < 5 || durationMinutes > 240 || date == null
                || date.isBefore(LocalDate.now(branchZone(branch)))) {
            throw new com.hms.common.exception.BusinessValidationException(
                    "APPOINTMENT_SLOT_QUERY_INVALID",
                    "Choose a valid future date and duration between 5 and 240 minutes");
        }
        Integer doctorCount = jdbc.queryForObject(
                "select count(*) from doctor_profiles d join users u on u.id=d.user_id "
                        + "join user_branches ub on ub.user_id=u.id and ub.organization_id=u.organization_id "
                        + "where d.id=? and u.organization_id=? and ub.branch_id=? and ub.status='ACTIVE' "
                        + "and d.status='ACTIVE'",
                Integer.class, doctorId, org, branch);
        Integer departmentCount = jdbc.queryForObject(
                "select count(*) from departments where id=? and organization_id=? and branch_id=? and status='ACTIVE'",
                Integer.class, departmentId, org, branch);
        if (!Integer.valueOf(1).equals(doctorCount) || !Integer.valueOf(1).equals(departmentCount)) {
            throw new ResourceNotFoundException("APPOINTMENT_REFERENCE_NOT_FOUND", "Appointment reference not found");
        }
        ZoneId zone = branchZone(branch);
        Integer holidayCount = jdbc.queryForObject(
                "select count(*) from holidays where organization_id=? and (branch_id is null or branch_id=?) and holiday_date=? and status='ACTIVE'",
                Integer.class, org, branch, java.sql.Date.valueOf(date));
        if (holidayCount != null && holidayCount > 0)
            return java.util.List.of();

        var schedules = jdbc.query(
                "select start_time,end_time,slot_duration_minutes from doctor_schedules where doctor_id=? and branch_id=? and department_id=? and status='ACTIVE' and day_of_week=? and (effective_from is null or effective_from<=?) and (effective_to is null or effective_to>=?) order by start_time",
                (rs, row) -> new Object[] { rs.getTime("start_time").toLocalTime(),
                        rs.getTime("end_time").toLocalTime(), rs.getInt("slot_duration_minutes") },
                doctorId, branch, departmentId, date.getDayOfWeek().getValue(), java.sql.Date.valueOf(date),
                java.sql.Date.valueOf(date));

        java.util.List<com.hms.modules.appointment.dto.response.AvailableAppointmentSlotResponse> result = new java.util.ArrayList<>();
        Instant now = Instant.now();
        for (Object[] schedule : schedules) {
            java.time.LocalTime startTime = (java.time.LocalTime) schedule[0];
            java.time.LocalTime endTime = (java.time.LocalTime) schedule[1];
            int interval = (Integer) schedule[2];
            // Ignore malformed legacy schedule rows instead of failing the entire
            // availability request.
            if (startTime == null || endTime == null || !startTime.isBefore(endTime))
                continue;
            if (interval <= 0)
                interval = durationMinutes;
            for (java.time.LocalTime time = startTime; !time.plusMinutes(durationMinutes).isAfter(endTime); time = time
                    .plusMinutes(interval)) {
                Instant start = date.atTime(time).atZone(zone).toInstant();
                Instant end = start.plusSeconds(durationMinutes * 60L);
                if (!start.isAfter(now))
                    continue;
                Integer unavailable = jdbc.queryForObject(
                        "select (select count(*) from doctor_leaves where doctor_id=? and (branch_id is null or branch_id=?) and status in ('ACTIVE','APPROVED') and start_at<? and end_at>?) + (select count(*) from doctor_blocked_slots where doctor_id=? and (branch_id is null or branch_id=?) and status='ACTIVE' and start_at<? and end_at>?)",
                        Integer.class, doctorId, branch, java.sql.Timestamp.from(end), java.sql.Timestamp.from(start),
                        doctorId, branch, java.sql.Timestamp.from(end), java.sql.Timestamp.from(start));
                if (unavailable == null || unavailable == 0) {
                    result.add(
                            new com.hms.modules.appointment.dto.response.AvailableAppointmentSlotResponse(start, end));
                }
            }
        }
        return result;
    }

    @Transactional(readOnly = true)
    public PageResponse<AppointmentResponse> list(UUID doctorId, UUID patientId, String status,
            String date, String from, String to,
            int page, int size) {
        return list(doctorId, patientId, status, date, from, to, page, size, null, null);
    }

    @Transactional(readOnly = true)
    public PageResponse<AppointmentResponse> list(UUID doctorId, UUID patientId, String status,
            String date, String from, String to,
            int page, int size, String queryText, String consultationType) {
        Pageable pageable = PageRequests.of(page, size,
                Sort.by(Sort.Direction.DESC, "scheduledStartAt")
                        .and(Sort.by(Sort.Direction.DESC, "id")));
        authorizationService.requirePermission("APPOINTMENT_VIEW");
        UUID org = authorizationService.requireOrganizationId(), branch = authorizationService.requireBranchId();
        UUID scopedDoctorId = doctorId;
        if (authorizationService.hasRole("DOCTOR")) {
            UUID assignedDoctorId = resolveCurrentDoctorProfileId();
            if (doctorId != null && !doctorId.equals(assignedDoctorId)) {
                throw new ResourceNotFoundException(NOT_FOUND_CODE, "Appointment not found");
            }
            scopedDoctorId = assignedDoctorId;
        }
        UUID selectedDoctorId = scopedDoctorId;
        String query = queryText == null || queryText.isBlank()
                ? null : queryText.trim().toLowerCase(java.util.Locale.ROOT);
        String type = consultationType == null || consultationType.isBlank()
                ? null : consultationType.trim().toUpperCase(java.util.Locale.ROOT);
        ZoneId zone = branchZone(branch);
        Instant start = date != null ? LocalDate.parse(date).atStartOfDay(zone).toInstant()
                : from == null ? null : LocalDate.parse(from).atStartOfDay(zone).toInstant();
        Instant end = date != null ? LocalDate.parse(date).plusDays(1).atStartOfDay(zone).toInstant()
                : to == null ? null : LocalDate.parse(to).plusDays(1).atStartOfDay(zone).toInstant();
        Specification<Appointment> criteria = (root, criteriaQuery, builder) -> {
            List<Predicate> predicates = new ArrayList<>(List.of(
                    builder.equal(root.get("organizationId"), org),
                    builder.equal(root.get("branchId"), branch),
                    selectedDoctorId == null ? builder.conjunction()
                            : builder.equal(root.get("doctorId"), selectedDoctorId),
                    patientId == null ? builder.conjunction() : builder.equal(root.get("patientId"), patientId),
                    status == null || status.isBlank() ? builder.conjunction()
                            : "WAITING".equalsIgnoreCase(status)
                                    ? root.get("status").in("WAITING", "CHECKED_IN")
                                    : builder.equal(root.get("status"), status),
                    type == null ? builder.conjunction()
                            : "CONSULTATION".equals(type)
                                    ? builder.or(builder.isNull(root.get("consultationFeeType")),
                                            builder.notEqual(root.get("consultationFeeType"), "FOLLOW_UP"))
                                    : builder.equal(root.get("consultationFeeType"), type),
                    start == null ? builder.conjunction()
                            : builder.greaterThanOrEqualTo(root.get("scheduledStartAt"), start),
                    end == null ? builder.conjunction()
                            : builder.lessThan(root.get("scheduledStartAt"), end)));
            if (query != null) {
                String pattern = "%" + query + "%";
                Subquery<UUID> patientMatch = criteriaQuery.subquery(UUID.class);
                Root<Patient> patient = patientMatch.from(Patient.class);
                List<Predicate> nameTerms = new ArrayList<>();
                for (String token : query.split("\\s+")) {
                    String tokenPattern = "%" + token + "%";
                    nameTerms.add(builder.or(
                            builder.like(builder.lower(patient.get("uhid")), tokenPattern),
                            builder.like(builder.lower(patient.get("firstName")), tokenPattern),
                            builder.like(builder.lower(patient.get("middleName")), tokenPattern),
                            builder.like(builder.lower(patient.get("lastName")), tokenPattern)));
                }
                patientMatch.select(patient.get("id")).where(
                        builder.equal(patient.get("id"), root.get("patientId")),
                        builder.equal(patient.get("organizationId"), org),
                        builder.and(nameTerms.toArray(Predicate[]::new)));
                predicates.add(builder.or(
                        builder.like(builder.lower(builder.coalesce(root.get("reason"), "")), pattern),
                        builder.like(builder.lower(root.get("appointmentNumber")), pattern),
                        builder.exists(patientMatch)));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
        Page<Appointment> results = repository.findAll(criteria, pageable);
        Map<UUID, Map<String, Object>> displays = appointmentDisplays(results.getContent());
        return PageResponse.from(results, appointment -> AppointmentMapper.withDisplay(appointment,
                displays.getOrDefault(appointment.getId(), Map.of())));
    }

    public UUID resolveCurrentDoctorProfileId() {
        authorizationService.requireRole("DOCTOR");
        UUID userId = authorizationService.currentUserId();
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        List<UUID> profiles = jdbc.queryForList("""
                select d.id
                from doctor_profiles d
                join users u on u.id=d.user_id
                join user_branches ub on ub.user_id=u.id
                    and ub.organization_id=u.organization_id
                    and ub.branch_id=? and ub.status='ACTIVE'
                where d.user_id=? and d.status='ACTIVE'
                  and u.organization_id=? and u.status='ACTIVE'
                  and exists (
                    select 1 from user_roles ur
                    join roles r on r.id=ur.role_id
                    where ur.user_id=u.id and ur.organization_id=?
                      and ur.branch_id=? and ur.status='ACTIVE'
                      and r.code='DOCTOR' and r.status='ACTIVE'
                  )
                """, UUID.class, branchId, userId, organizationId, organizationId, branchId);
        if (profiles.isEmpty()) {
            throw new ResourceNotFoundException("DOCTOR_PROFILE_NOT_FOUND",
                    "Active doctor profile not found in the current branch");
        }
        if (profiles.size() > 1) {
            throw new ConflictException("DOCTOR_PROFILE_AMBIGUOUS",
                    "More than one active doctor profile is assigned to this user");
        }
        return profiles.getFirst();
    }

    @Transactional(readOnly = true)
    public AppointmentResponse get(UUID id) {
        authorizationService.requirePermission("APPOINTMENT_VIEW");
        return response(require(id));
    }

    @Transactional
    public AppointmentResponse create(AppointmentRequest request) {
        authorizationService.requirePermission("APPOINTMENT_CREATE");
        UUID orgId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        UUID userId = authorizationService.currentUserId();

        validateConsultationMode(request.consultationMode());
        boolean manualSelection = request.appointmentDate() != null || request.appointmentTime() != null;
        if (manualSelection && !authorizationService.hasRole("RECEPTIONIST"))
            throw new com.hms.common.exception.BusinessValidationException(
                    "APPOINTMENT_TIME_INVALID", "Manual date and time booking is for Receptionist appointments");
        Instant start = manualSelection
                ? toBranchInstant(request.appointmentDate(), request.appointmentTime(), branchId, true)
                : request.scheduledStartAt();
        if (start == null) {
            throw new com.hms.common.exception.BusinessValidationException(
                    "APPOINTMENT_TIME_INVALID", "Appointment date and time are required");
        }
        Instant end = request.scheduledEndAt() != null ? request.scheduledEndAt() : start.plusSeconds(1800);
        boolean availabilityOverride = manualSelection
                && authorizationService.hasPermission("APPOINTMENT_AVAILABILITY_OVERRIDE");
        validateBooking(request, orgId, branchId, start, end, null, !availabilityOverride);
        ConsultationFeeResponse fee = consultationFee(request.doctorId(), request.appointmentTypeId(),
                request.patientId(), start);

        Appointment entity = new Appointment();
        AppointmentMapper.apply(entity, request);
        entity.setOrganizationId(orgId);
        entity.setBranchId(branchId);
        entity.setBookedBy(userId);
        entity.setScheduledStartAt(start);
        entity.setScheduledEndAt(end);
        entity.setStatus("BOOKED");
        entity.setAppointmentNumber(numberingService.next("APPOINTMENT", orgId, branchId, "APT-"));
        Instant now = Instant.now();
        entity.setBookedAt(now);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        Appointment saved = repository.saveAndFlush(entity);
        entity.setConsultationFeeVersionId(fee.doctorFeeId());
        entity.setConsultationFeeType(fee.consultationType());
        entity.setConsultationFee(fee.fee());
        entity.setConsultationCurrency(fee.currencyCode());
        entity.setFollowUpValidityDaysSnapshot(fee.followUpValidityDays());
        entity.setFollowUpEligibleUntil(fee.eligibleUntil());
        jdbc.update(
                "update appointments set consultation_fee_version_id=?, consultation_fee_snapshot=?, consultation_currency=?, consultation_fee_type=?, follow_up_original_consultation_id=?, follow_up_validity_days_snapshot=?, follow_up_eligible_until=? where id=?",
                fee.doctorFeeId(), fee.fee(), fee.currencyCode(),
                fee.consultationType(),
                "FOLLOW_UP".equals(fee.consultationType()) && fee.eligibility() != null
                        ? fee.eligibility().originalConsultationId() : null,
                "FOLLOW_UP".equals(fee.consultationType()) ? fee.followUpValidityDays() : null,
                "FOLLOW_UP".equals(fee.consultationType()) ? fee.eligibleUntil() : null,
                saved.getId());
        appointmentBillingService.createFor(saved, request);
        audit.record(com.hms.modules.audit.service.AuditService.AuditEntry
                .of("APPOINTMENT", "APPOINTMENT_CREATED", "Appointment", saved.getId())
                .withPatient(saved.getPatientId()));
        return response(saved);
    }

    @Transactional
    public AppointmentResponse update(UUID id, AppointmentRequest request) {
        authorizationService.requirePermission("APPOINTMENT_UPDATE");
        Appointment entity = requireLocked(id);
        if (!Set.of("BOOKED", "SCHEDULED", "CONFIRMED").contains(entity.getStatus())) {
            throw new InvalidStateTransitionException("Only unstarted appointments can be rescheduled");
        }
        boolean manualSelection = request.appointmentDate() != null || request.appointmentTime() != null;
        if (manualSelection && !authorizationService.hasRole("RECEPTIONIST"))
            throw new com.hms.common.exception.BusinessValidationException(
                    "APPOINTMENT_TIME_INVALID", "Manual date and time booking is for Receptionist appointments");
        Instant start = manualSelection
                ? toBranchInstant(request.appointmentDate(), request.appointmentTime(), entity.getBranchId(), true)
                : request.scheduledStartAt();
        if (start == null) {
            throw new com.hms.common.exception.BusinessValidationException("APPOINTMENT_TIME_INVALID",
                    "Appointment start time is required when updating");
        }
        Instant end = request.scheduledEndAt() == null ? start.plusSeconds(1800)
                : request.scheduledEndAt();
        boolean availabilityOverride = manualSelection
                && authorizationService.hasPermission("APPOINTMENT_AVAILABILITY_OVERRIDE");
        validateBooking(request, entity.getOrganizationId(), entity.getBranchId(), start, end, id,
                !availabilityOverride);
        if (!java.util.Objects.equals(entity.getDoctorId(), request.doctorId())
                || !java.util.Objects.equals(entity.getAppointmentTypeId(), request.appointmentTypeId()))
            throw new com.hms.common.exception.BusinessValidationException("APPOINTMENT_FEE_IDENTITY_CHANGED",
                    "Cancel and rebook to change the doctor or consultation type");
        validateFollowUpSnapshot(entity, start);
        AppointmentMapper.apply(entity, request);
        entity.setScheduledStartAt(start);
        entity.setScheduledEndAt(end);
        entity.setUpdatedAt(Instant.now());
        audit.record(com.hms.modules.audit.service.AuditService.AuditEntry
                .of("APPOINTMENT", "APPOINTMENT_UPDATED", "Appointment", id).withPatient(entity.getPatientId()));
        return response(repository.save(entity));
    }

    @Transactional
    public AppointmentResponse updateStatus(UUID id, String newStatus) {
        authorizationService
                .requirePermission("CANCELLED".equals(newStatus) ? "APPOINTMENT_CANCEL" : "APPOINTMENT_UPDATE");
        if ("COMPLETED".equals(newStatus)) {
            throw new ConflictException("CONSULTATION_WORKFLOW_REQUIRED",
                    "Complete the consultation through the authorized Doctor workflow");
        }
        Appointment entity = requireLocked(id);
        String current = entity.getStatus();
        if (current == null) {
            current = "SCHEDULED";
        }
        if (!isValidTransition(current, newStatus)) {
            throw new InvalidStateTransitionException(
                    "Invalid appointment state transition from " + current + " to " + newStatus);
        }
        if ("CONFIRMED".equals(newStatus))
            validateFollowUpSnapshot(entity, entity.getScheduledStartAt());
        if ("CANCELLED".equals(newStatus)) {
            appointmentBillingService.cancelUnpaidAppointmentBill(entity);
        }
        entity.setStatus(newStatus);
        entity.setUpdatedAt(Instant.now());
        audit.record(com.hms.modules.audit.service.AuditService.AuditEntry
                .of("APPOINTMENT", "APPOINTMENT_STATUS_CHANGED", "Appointment", id).withPatient(entity.getPatientId())
                .withSnapshot(current, newStatus));
        return response(repository.save(entity));
    }

    @Transactional
    public AppointmentResponse updateStatusFromApi(UUID id, String newStatus) {
        if (newStatus != null && Set.of("CHECKED_IN", "WAITING", "IN_CONSULTATION").contains(newStatus)) {
            authorizationService.requirePermission("APPOINTMENT_UPDATE");
            throw new ConflictException("APPOINTMENT_STATUS_WORKFLOW_REQUIRED",
                    "Use the check-in or Doctor consultation workflow to advance this appointment");
        }
        return updateStatus(id, newStatus);
    }

    @Transactional
    public AppointmentResponse confirm(UUID id) {
        return updateStatus(id, "CONFIRMED");
    }

    @Transactional
    public AppointmentResponse checkIn(UUID id) {
        authorizationService.requirePermission("APPOINTMENT_CHECK_IN");
        Appointment entity = requireLocked(id);
        if (!"CHECKED_IN".equals(entity.getStatus()) && !isValidTransition(entity.getStatus(), "CHECKED_IN")) {
            throw new InvalidStateTransitionException(
                    "Invalid appointment state transition from " + entity.getStatus() + " to CHECKED_IN");
        }
        UUID doctorUserId = jdbc.queryForObject("select user_id from doctor_profiles where id=?", UUID.class,
                entity.getDoctorId());
        opdVisitService.createCheckedInAppointmentVisit(new com.hms.modules.opd.dto.request.OpdVisitRequest(
                entity.getOrganizationId(), entity.getBranchId(), entity.getPatientId(), doctorUserId,
                entity.getDepartmentId(), entity.getId(), null, "REGISTERED", Instant.now()));
        if (!"CHECKED_IN".equals(entity.getStatus())) {
            entity.setStatus("CHECKED_IN");
            audit.record(com.hms.modules.audit.service.AuditService.AuditEntry
                    .of("APPOINTMENT", "APPOINTMENT_CHECKED_IN", "Appointment", id).withPatient(entity.getPatientId()));
        }
        if (entity.getCheckedInAt() == null) entity.setCheckedInAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
        repository.save(entity);
        return response(entity);
    }

    @Transactional
    AppointmentResponse autoCheckInFromDoctorWorkflow(UUID id) {
        authorizationService.requireRole("DOCTOR");
        authorizationService.requirePermission("CONSULTATION_CREATE");
        Appointment entity = requireLocked(id);
        String current = entity.getStatus();
        if ("CANCELLED".equals(current) || "COMPLETED".equals(current)) return response(entity);

        boolean lifecycleCheckedIn = current != null
                && Set.of("CHECKED_IN", "WAITING", "IN_CONSULTATION", "IN_PROGRESS").contains(current);
        boolean alreadyCheckedIn = entity.getCheckedInAt() != null || lifecycleCheckedIn;
        boolean changed = false;
        if (!alreadyCheckedIn) {
            entity.setCheckedInAt(Instant.now());
            entity.setAutoCheckedIn(true);
            audit.record(com.hms.modules.audit.service.AuditService.AuditEntry
                    .of("APPOINTMENT", "AUTO_CHECK_IN_ON_CONSULT_START", "Appointment", id)
                    .withPatient(entity.getPatientId())
                    .withSnapshot(current, "CHECKED_IN"));
            changed = true;
        }
        if (!lifecycleCheckedIn) {
            entity.setStatus("CHECKED_IN");
            changed = true;
        }
        if (changed) {
            entity.setUpdatedAt(Instant.now());
            repository.save(entity);
        }
        return response(entity);
    }

    @Transactional
    public AppointmentResponse cancel(UUID id) {
        return updateStatus(id, "CANCELLED");
    }

    @Transactional
    public AppointmentResponse noShow(UUID id) {
        return updateStatus(id, "NO_SHOW");
    }

    @Transactional
    public AppointmentResponse complete(UUID id) {
        return updateStatus(id, "COMPLETED");
    }

    @Transactional
    AppointmentResponse completeFromDoctorWorkflow(UUID id) {
        authorizationService.requireRole("DOCTOR");
        authorizationService.requirePermission("CONSULTATION_COMPLETE");
        Appointment entity = requireLocked(id);
        if (!"IN_CONSULTATION".equals(entity.getStatus())) {
            throw new InvalidStateTransitionException(
                    "Only an in-consultation appointment can be completed through the Doctor workflow");
        }
        entity.setStatus("COMPLETED");
        entity.setUpdatedAt(Instant.now());
        audit.record(com.hms.modules.audit.service.AuditService.AuditEntry
                .of("APPOINTMENT", "APPOINTMENT_STATUS_CHANGED", "Appointment", id)
                .withPatient(entity.getPatientId())
                .withSnapshot("IN_CONSULTATION", "COMPLETED"));
        return response(repository.save(entity));
    }

    @Transactional
    AppointmentResponse startFromDoctorWorkflow(UUID id, String newStatus) {
        authorizationService.requireRole("DOCTOR");
        authorizationService.requirePermission("CONSULTATION_CREATE");
        Appointment entity = requireLocked(id);
        String current = entity.getStatus();
        if (!isValidTransition(current, newStatus)
                || !"IN_CONSULTATION".equals(newStatus) && !"WAITING".equals(newStatus)) {
            throw new InvalidStateTransitionException(
                    "Invalid appointment state transition from " + current + " to " + newStatus);
        }
        entity.setStatus(newStatus);
        entity.setUpdatedAt(Instant.now());
        audit.record(com.hms.modules.audit.service.AuditService.AuditEntry
                .of("APPOINTMENT", "APPOINTMENT_STATUS_CHANGED", "Appointment", id)
                .withPatient(entity.getPatientId())
                .withSnapshot(current, newStatus));
        return response(repository.save(entity));
    }

    private boolean isValidTransition(String from, String to) {
        Map<String, Set<String>> allowed = Map.of(
                "BOOKED", Set.of("CONFIRMED", "CANCELLED", "NO_SHOW"),
                "SCHEDULED", Set.of("CONFIRMED", "CANCELLED", "NO_SHOW"),
                "CONFIRMED", Set.of("CHECKED_IN", "CANCELLED", "NO_SHOW"),
                "CHECKED_IN", Set.of("WAITING", "CANCELLED", "NO_SHOW"),
                "WAITING", Set.of("IN_CONSULTATION", "CANCELLED"),
                "IN_PROGRESS", Set.of("IN_CONSULTATION", "COMPLETED", "CANCELLED"),
                "IN_CONSULTATION", Set.of("COMPLETED"),
                "COMPLETED", Set.of(),
                "CANCELLED", Set.of(),
                "NO_SHOW", Set.of());
        return allowed.getOrDefault(from, Set.of()).contains(to) || from.equals(to);
    }

    private AppointmentResponse response(Appointment appointment) {
        return AppointmentMapper.withDisplay(appointment,
                appointmentDisplays(List.of(appointment)).getOrDefault(appointment.getId(), Map.of()));
    }

    /**
     * Read-only joins keep receptionist lists human-readable without trusting
     * client-side IDs.
     */
    private Map<UUID, Map<String, Object>> appointmentDisplays(List<Appointment> appointments) {
        if (appointments.isEmpty())
            return Map.of();
        UUID[] ids = appointments.stream().map(appointment -> appointment.getId()).toArray(UUID[]::new);
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        return jdbc.query(
                "select a.id, p.uhid patient_mrn, concat_ws(' ', p.first_name, p.middle_name, p.last_name) patient_name, "
                        + "coalesce(contact.contact_value, '') patient_phone, "
                        + "coalesce(date_part('year', age(current_date, p.date_of_birth))::int, p.estimated_age_years) patient_age, "
                        + "coalesce(gm.name, gm.code) patient_gender, "
                        + "concat_ws(' ', u.first_name, u.last_name) doctor_name, d.name department_name, at.name appointment_type_name, "
                        + "a.consultation_fee_snapshot booking_fee, ov.visit_number opd_token, ov.status queue_status "
                        + ", coalesce(payment_totals.gross_collected, 0) gross_collected, "
                        + "coalesce(refund_totals.total_refunded, 0) total_refunded, "
                        + "coalesce(pb.outstanding_amount, a.consultation_fee_snapshot) outstanding_amount, "
                        + "pb.bill_number, receipt.receipt_number, pb.id patient_bill_id, "
                        + "pb.grand_total total_amount, pb.status bill_status "
                        + "from appointments a join patients p on p.id=a.patient_id "
                        + "left join lateral (select c.contact_value from patient_contacts c "
                        + "where c.patient_id=p.id and upper(c.contact_type) in ('PHONE','MOBILE') "
                        + "order by c.is_primary desc nulls last, c.created_at desc nulls last limit 1) contact on true "
                        + "left join gender_masters gm on gm.id=p.gender_id "
                        + "join doctor_profiles dp on dp.id=a.doctor_id join users u on u.id=dp.user_id "
                        + "join departments d on d.id=a.department_id join appointment_types at on at.id=a.appointment_type_id "
                        + "left join opd_visits ov on ov.appointment_id=a.id "
                        + "left join patient_bills pb on pb.appointment_id=a.id "
                        + "and pb.organization_id=a.organization_id and pb.branch_id=a.branch_id "
                        + "and pb.patient_id=a.patient_id "
                        + "left join lateral (select coalesce(sum(pp.amount), 0) gross_collected "
                        + "from patient_payments pp where pp.patient_bill_id=pb.id "
                        + "and pb.organization_id=a.organization_id and pb.branch_id=a.branch_id "
                        + "and pp.status in ('SUCCESS', 'COMPLETED')) payment_totals on true "
                        + "left join lateral (select coalesce(sum(r.amount), 0) total_refunded "
                        + "from patient_refunds r join patient_payments pp "
                        + "on pp.id=r.patient_payment_id and pp.patient_bill_id=pb.id "
                        + "where pb.organization_id=a.organization_id and pb.branch_id=a.branch_id "
                        + "and pp.status in ('SUCCESS', 'COMPLETED') "
                        + "and r.status='PROCESSED') refund_totals on true "
                        + "left join lateral (select pr.receipt_number from patient_payments pp "
                        + "join patient_receipts pr on pr.patient_payment_id=pp.id "
                        + "where pp.patient_bill_id=pb.id and pp.status in ('SUCCESS','COMPLETED') "
                        + "order by pr.issued_at desc limit 1) receipt on true "
                        + "where a.id = any (?::uuid[]) and a.organization_id=? and a.branch_id=?",
                statement -> {
                    statement.setArray(1, statement.getConnection().createArrayOf("uuid", ids));
                    statement.setObject(2, organizationId);
                    statement.setObject(3, branchId);
                },
                resultSet -> {
                    Map<UUID, Map<String, Object>> result = new HashMap<>();
                    while (resultSet.next()) {
                        Map<String, Object> row = new HashMap<>();
                        for (String column : List.of("patient_mrn", "patient_name", "patient_phone", "patient_age", "patient_gender",
                                "doctor_name", "department_name",
                                "appointment_type_name", "booking_fee", "opd_token", "queue_status",
                                "gross_collected", "total_refunded", "outstanding_amount", "bill_number",
                                "receipt_number", "patient_bill_id", "total_amount", "bill_status"))
                            row.put(column, resultSet.getObject(column));
                        BigDecimal fee = resultSet.getBigDecimal("total_amount");
                        if (fee == null) {
                            fee = resultSet.getBigDecimal("booking_fee");
                        }
                        AppointmentPaymentStatusPolicy.Summary paymentSummary =
                                AppointmentPaymentStatusPolicy.summarize(
                                        fee,
                                        resultSet.getBigDecimal("gross_collected"),
                                        resultSet.getBigDecimal("total_refunded"));
                        row.put("payment_status", "CANCELLED".equalsIgnoreCase(
                                resultSet.getString("bill_status"))
                                ? "CANCELLED" : paymentSummary.status());
                        row.put("paid_amount", paymentSummary.netRetainedAmount());
                        row.put("gross_collected", paymentSummary.grossCollected());
                        row.put("total_refunded", paymentSummary.totalRefunded());
                        row.put("net_retained", paymentSummary.netRetainedAmount());
                        row.put("outstanding_balance", resultSet.getBigDecimal("outstanding_amount"));
                        result.put(resultSet.getObject("id", UUID.class), row);
                    }
                    return result;
                });
    }

    private Appointment require(UUID id) {
        Appointment entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Appointment not found"));
        requireScope(entity);
        return entity;
    }

    private Appointment requireLocked(UUID id) {
        Appointment entity = repository.findForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Appointment not found"));
        requireScope(entity);
        return entity;
    }

    private void requireScope(Appointment entity) {
        if (!authorizationService.requireOrganizationId().equals(entity.getOrganizationId())
                || !authorizationService.requireBranchId().equals(entity.getBranchId())) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Appointment not found");
        }
        Integer patientInBranch = jdbc.queryForObject(
                "select count(*) from patients where id=? and organization_id=? and branch_id=?",
                Integer.class, entity.getPatientId(), entity.getOrganizationId(), entity.getBranchId());
        Integer doctorInBranch = jdbc.queryForObject(
                "select count(*) from doctor_profiles d join user_branches ub on ub.user_id=d.user_id "
                        + "where d.id=? and ub.organization_id=? and ub.branch_id=? and ub.status='ACTIVE'",
                Integer.class, entity.getDoctorId(), entity.getOrganizationId(), entity.getBranchId());
        if (!Integer.valueOf(1).equals(patientInBranch) || !Integer.valueOf(1).equals(doctorInBranch)) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Appointment not found");
        }
        if (authorizationService.hasRole("DOCTOR")) {
            Integer assigned = jdbc.queryForObject(
                    "select count(*) from doctor_profiles where id=? and user_id=? and status='ACTIVE'",
                    Integer.class, entity.getDoctorId(), authorizationService.currentUserId());
            if (!Integer.valueOf(1).equals(assigned)) {
                throw new ResourceNotFoundException(NOT_FOUND_CODE, "Appointment not found");
            }
        }
    }

    private ZoneId branchZone(UUID branch) {
        String zone = jdbc.queryForObject("select timezone from branches where id = ?", String.class, branch);
        return ZoneId.of(zone == null || zone.isBlank() ? "UTC" : zone);
    }

    private void validateFollowUpSnapshot(Appointment appointment, Instant at) {
        if (followUpEligibility == null)
            return;
        if (consultationPricing.resolve(appointment.getOrganizationId(), appointment.getDoctorId(),
                appointment.getBranchId(), Instant.now()) == null)
            throw new com.hms.common.exception.BusinessValidationException("DOCTOR_FEE_NOT_CONFIGURED",
                    "Applicable consultation fees are required before confirmation");
        var state = jdbc.queryForList(
                "select consultation_fee_type,follow_up_original_consultation_id,consultation_fee_snapshot,follow_up_validity_days_snapshot from appointments where id=?",
                appointment.getId());
        if (state.isEmpty() || state.getFirst().get("consultation_fee_snapshot") == null)
            throw new com.hms.common.exception.BusinessValidationException("DOCTOR_FEE_NOT_CONFIGURED",
                    "A validated appointment fee is required");
        if ("FOLLOW_UP".equals(state.getFirst().get("consultation_fee_type"))) {
            var eligibility = followUpEligibility.evaluate(appointment.getPatientId(), appointment.getDoctorId(), at);
            if (!eligibility.eligible() || !java.util.Objects.equals(eligibility.originalConsultationId(),
                    state.getFirst().get("follow_up_original_consultation_id")))
                throw new com.hms.common.exception.BusinessValidationException("FOLLOW_UP_ELIGIBILITY_CHANGED",
                        "Follow-up eligibility changed; cancel and rebook using the applicable new consultation fee");
        }
    }

    private void validateBooking(AppointmentRequest request, UUID org, UUID branch, Instant start, Instant end,
            UUID exclude, boolean checkAvailability) {
        if (request.consultationMode() != null) {
            validateConsultationMode(request.consultationMode());
        }
        if (start == null || !end.isAfter(start))
            throw new com.hms.common.exception.BusinessValidationException("APPOINTMENT_TIME_INVALID",
                    "End must be after start");
        Integer valid = jdbc.queryForObject(
                "select count(*) from doctor_profiles d join users u on u.id=d.user_id "
                        + "join user_branches ub on ub.user_id=u.id and ub.organization_id=u.organization_id "
                        + "where d.id=? and u.organization_id=? and ub.branch_id=? and ub.status='ACTIVE' "
                        + "and u.status='ACTIVE' and d.status='ACTIVE' "
                        + "and exists (select 1 from user_roles ur join roles r on r.id=ur.role_id "
                        + "where ur.user_id=u.id and ur.organization_id=? and ur.branch_id=? "
                        + "and ur.status='ACTIVE' and r.code='DOCTOR' and r.status='ACTIVE')",
                Integer.class, request.doctorId(), org, branch, org, branch);
        Integer patient = jdbc.queryForObject(
                "select count(*) from patients where id=? and organization_id=? and branch_id=? and status='ACTIVE'",
                Integer.class, request.patientId(), org, branch);
        Integer department = jdbc.queryForObject(
                "select count(*) from departments where id=? and organization_id=? and branch_id=? and status='ACTIVE'",
                Integer.class, request.departmentId(), org, branch);
        Integer type = jdbc.queryForObject(
                "select count(*) from appointment_types where id=? and organization_id=? and (branch_id is null or branch_id=?) and status='ACTIVE'",
                Integer.class, request.appointmentTypeId(), org, branch);
        if (!Integer.valueOf(1).equals(valid) || !Integer.valueOf(1).equals(patient)
                || !Integer.valueOf(1).equals(department) || !Integer.valueOf(1).equals(type)) {
            throw new ResourceNotFoundException("APPOINTMENT_REFERENCE_NOT_FOUND", "Appointment reference not found");
        }
        Integer doctorDepartment = jdbc.queryForObject(
                "select count(*) from doctor_profiles d join users u on u.id=d.user_id "
                        + "join user_departments ud on ud.user_id=u.id and ud.status='ACTIVE' "
                        + "join departments dep on dep.id=ud.department_id "
                        + "where d.id=? and d.status='ACTIVE' and u.organization_id=? and u.status='ACTIVE' "
                        + "and ud.department_id=? and dep.organization_id=? and dep.branch_id=? and dep.status='ACTIVE'",
                Integer.class, request.doctorId(), org, request.departmentId(), org, branch);
        if (doctorDepartment == null || doctorDepartment == 0) {
            throw new com.hms.common.exception.BusinessValidationException(
                    "APPOINTMENT_DOCTOR_DEPARTMENT_MISMATCH",
                    "Selected doctor is not assigned to the selected department in this branch");
        }
        if (checkAvailability) {
            var localStart = start.atZone(branchZone(branch));
            var localEnd = end.atZone(branchZone(branch));
            if (!localStart.toLocalDate().equals(localEnd.toLocalDate()))
                throw new ConflictException("APPOINTMENT_SLOT_UNAVAILABLE", "Slot must fall within one business day");
            Integer schedules = jdbc.queryForObject(
                    "select count(*) from doctor_schedules where doctor_id=? and branch_id=? and department_id=? and status='ACTIVE' and day_of_week=? and start_time<=? and end_time>=? and (effective_from is null or effective_from<=?) and (effective_to is null or effective_to>=?)",
                    Integer.class,
                    request.doctorId(), branch, request.departmentId(), localStart.getDayOfWeek().getValue(),
                    java.sql.Time.valueOf(localStart.toLocalTime()), java.sql.Time.valueOf(localEnd.toLocalTime()),
                    java.sql.Date.valueOf(localStart.toLocalDate()), java.sql.Date.valueOf(localStart.toLocalDate()));
            Integer holidays = jdbc.queryForObject(
                    "select count(*) from holidays where organization_id=? and (branch_id is null or branch_id=?) and holiday_date=? and status='ACTIVE'",
                    Integer.class, org, branch, java.sql.Date.valueOf(localStart.toLocalDate()));
            Integer unavailable = jdbc.queryForObject(
                    "select (select count(*) from doctor_leaves where doctor_id=? and (branch_id is null or branch_id=?) and status in ('ACTIVE','APPROVED') and start_at<? and end_at>?) + (select count(*) from doctor_blocked_slots where doctor_id=? and (branch_id is null or branch_id=?) and status='ACTIVE' and start_at<? and end_at>?)",
                    Integer.class,
                    request.doctorId(), branch, java.sql.Timestamp.from(end), java.sql.Timestamp.from(start),
                    request.doctorId(), branch, java.sql.Timestamp.from(end), java.sql.Timestamp.from(start));
            if (schedules == null || schedules == 0 || holidays == null || holidays > 0 || unavailable == null
                    || unavailable > 0)
                throw new ConflictException("APPOINTMENT_SLOT_UNAVAILABLE", "Doctor slot is not available");
        }
    }

    private Instant toBranchInstant(LocalDate date, LocalTime time, UUID branch, boolean rejectPastDate) {
        if (date == null || time == null)
            throw new com.hms.common.exception.BusinessValidationException(
                    "APPOINTMENT_TIME_INVALID", "Appointment date and time are required");
        ZoneId zone = branchZone(branch);
        if (rejectPastDate && date.isBefore(LocalDate.now(zone)))
            throw new com.hms.common.exception.BusinessValidationException(
                    "APPOINTMENT_DATE_IN_PAST", "Appointment date cannot be in the past");
        LocalDateTime localDateTime = LocalDateTime.of(date, time);
        if (zone.getRules().getValidOffsets(localDateTime).isEmpty())
            throw new com.hms.common.exception.BusinessValidationException(
                    "APPOINTMENT_TIME_INVALID", "Appointment time does not exist in the branch timezone");
        return localDateTime.atZone(zone).toInstant();
    }

    private String selectedConsultationFeeType(UUID appointmentTypeId, String fallback) {
        String identity = jdbc.queryForObject(
                "select upper(coalesce(code, '') || ' ' || coalesce(name, '')) from appointment_types where id=?",
                String.class, appointmentTypeId);
        if (identity != null && identity.matches(".*FOLLOW.?UP.*"))
            return "FOLLOW_UP";
        if (identity != null && identity.matches(".*(NEW|FIRST.?VISIT).*"))
            return "NEW";
        return fallback;
    }

    private void validateConsultationMode(String consultationMode) {
        if (consultationMode == null || !SUPPORTED_CONSULTATION_MODES.contains(consultationMode)) {
            throw new com.hms.common.exception.BusinessValidationException(
                    "APPOINTMENT_CONSULTATION_MODE_INVALID", "Choose a supported consultation mode");
        }
    }
}
