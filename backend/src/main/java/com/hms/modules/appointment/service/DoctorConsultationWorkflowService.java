package com.hms.modules.appointment.service;

import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.appointment.dto.response.AppointmentResponse;
import com.hms.modules.clinical.dto.request.ConsultationRequest;
import com.hms.modules.clinical.dto.request.InvestigationItemRequest;
import com.hms.modules.clinical.dto.response.ConsultationResponse;
import com.hms.modules.clinical.dto.response.ConsultationFollowUpResponse;
import com.hms.modules.clinical.dto.response.InvestigationItemResponse;
import com.hms.modules.clinical.repository.ConsultationRepository;
import com.hms.modules.clinical.service.ConsultationService;
import com.hms.modules.clinical.service.PrescriptionService;
import com.hms.modules.laboratory.dto.request.LabOrderItemRequest;
import com.hms.modules.laboratory.dto.request.LabOrderRequest;
import com.hms.modules.laboratory.service.LabOrderService;
import com.hms.modules.opd.entity.OpdVisit;
import com.hms.modules.opd.repository.OpdVisitRepository;
import com.hms.modules.opd.service.OpdVisitService;
import com.hms.modules.radiology.dto.request.RadiologyOrderRequest;
import com.hms.modules.radiology.service.RadiologyOrderService;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.Instant;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class DoctorConsultationWorkflowService {
    public record Workspace(AppointmentResponse appointment, UUID opdVisitId,
                            ConsultationResponse consultation, PrescriptionSnapshot prescriptionSnapshot) {
        public Workspace(AppointmentResponse appointment, UUID opdVisitId,
                ConsultationResponse consultation) {
            this(appointment, opdVisitId, consultation, null);
        }
    }

    public record PrescriptionMedicineSnapshot(String name, String dose, String frequency,
            Integer duration, String durationUnit, String foodTiming, String notes, BigDecimal qty) {}

    public record PrescriptionSnapshot(UUID appointmentId, UUID visitId, UUID patientId, UUID branchId,
            List<PrescriptionMedicineSnapshot> medicines, List<InvestigationItemResponse> investigations,
            String advice, ConsultationFollowUpResponse followUp, Instant visitDate) {}

    private final AuthorizationService authorization;
    private final JdbcTemplate jdbc;
    private final AppointmentService appointments;
    private final OpdVisitRepository visits;
    private final OpdVisitService opdVisits;
    private final ConsultationRepository consultations;
    private final ConsultationService consultationService;
    private final PrescriptionService prescriptions;
    private final LabOrderService labOrders;
    private final RadiologyOrderService radiologyOrders;

    public DoctorConsultationWorkflowService(AuthorizationService authorization, JdbcTemplate jdbc,
            AppointmentService appointments, OpdVisitRepository visits, OpdVisitService opdVisits,
            ConsultationRepository consultations, ConsultationService consultationService,
            PrescriptionService prescriptions, LabOrderService labOrders,
            RadiologyOrderService radiologyOrders) {
        this.authorization = authorization;
        this.jdbc = jdbc;
        this.appointments = appointments;
        this.visits = visits;
        this.opdVisits = opdVisits;
        this.consultations = consultations;
        this.consultationService = consultationService;
        this.prescriptions = prescriptions;
        this.labOrders = labOrders;
        this.radiologyOrders = radiologyOrders;
    }

    @Transactional
    public Workspace get(UUID appointmentId) {
        authorization.requireRole("DOCTOR");
        authorization.requirePermission("APPOINTMENT_VIEW");
        lockAppointment(appointmentId);
        AppointmentResponse appointment = requireAssignedAppointment(appointmentId, true);
        appointment = ensureCheckedIn(appointment);
        OpdVisit visit = visits.findByAppointmentId(appointmentId).orElse(null);
        if (visit == null) return new Workspace(appointment, null, null);
        requireAssignedVisit(appointment, visit);
        ConsultationResponse consultation = consultationService.listByVisit(visit.getId()).stream()
                .max(Comparator.comparing(item -> item.createdAt() == null
                        ? java.time.Instant.MIN : item.createdAt()))
                .orElse(null);
        return new Workspace(appointment, visit.getId(),
                consultation == null ? null : withDetails(consultation, visit.getId(), null));
    }

    @Transactional
    public Workspace start(UUID appointmentId) {
        authorization.requireRole("DOCTOR");
        authorization.requirePermission("CONSULTATION_CREATE");
        lockAppointment(appointmentId);
        AppointmentResponse appointment = requireAssignedAppointment(appointmentId, true);
        if ("CANCELLED".equals(appointment.status()) || "COMPLETED".equals(appointment.status())) {
            throw new BusinessValidationException("APPOINTMENT_NOT_STARTABLE",
                    "This appointment cannot be started");
        }
        appointment = ensureCheckedIn(appointment);
        OpdVisit visit = visits.findByAppointmentId(appointmentId).orElseThrow(() ->
                new BusinessValidationException("APPOINTMENT_NOT_CHECKED_IN",
                        "The assigned appointment check-in could not be completed"));
        requireAssignedVisit(appointment, visit);
        if (!"IN_CONSULTATION".equals(visit.getStatus())) {
            if (!List.of("REGISTERED", "WAITING").contains(visit.getStatus())) {
                throw new BusinessValidationException("OPD_VISIT_NOT_STARTABLE",
                        "The assigned OPD visit is not ready to start");
            }
            if ("CHECKED_IN".equals(appointment.status())) {
                appointment = appointments.startFromDoctorWorkflow(appointmentId, "WAITING");
            }
            if (!"IN_CONSULTATION".equals(appointment.status())) {
                appointment = appointments.startFromDoctorWorkflow(appointmentId, "IN_CONSULTATION");
            }
            opdVisits.startFromDoctorWorkflow(visit.getId());
        }
        ConsultationResponse consultation = consultations.findByOpdVisitId(visit.getId()).stream()
                .max(Comparator.comparing(item -> item.getCreatedAt() == null
                        ? java.time.Instant.MIN : item.getCreatedAt()))
                .map(com.hms.modules.clinical.mapper.ConsultationMapper::toResponse)
                .orElseGet(() -> consultationService.create(visit.getId(),
                        new ConsultationRequest(visit.getDoctorId(), null, null, null, null, null, "DRAFT", null)));
        if (!List.of("DRAFT", "IN_PROGRESS").contains(consultation.status())) {
            throw new BusinessValidationException("CONSULTATION_NOT_STARTABLE",
                    "The assigned consultation is not editable");
        }
        return new Workspace(appointments.get(appointmentId), visit.getId(),
                withDetails(consultation, visit.getId(), null));
    }

    private AppointmentResponse ensureCheckedIn(AppointmentResponse appointment) {
        if ("CANCELLED".equals(appointment.status()) || "COMPLETED".equals(appointment.status())) {
            return appointment;
        }
        boolean alreadyCheckedIn = appointment.checkedInAt() != null
                || List.of("CHECKED_IN", "WAITING", "IN_CONSULTATION", "IN_PROGRESS")
                        .contains(appointment.status());
        if (!alreadyCheckedIn) {
            appointment = appointments.autoCheckInFromDoctorWorkflow(appointment.id());
        }
        if (visits.findByAppointmentId(appointment.id()).isEmpty()) {
            opdVisits.createCheckedInAppointmentVisit(new com.hms.modules.opd.dto.request.OpdVisitRequest(
                    appointment.organizationId(), appointment.branchId(), appointment.patientId(),
                    authorization.currentUserId(), appointment.departmentId(), appointment.id(),
                    null, "REGISTERED", Instant.now()));
        }
        return appointment;
    }

    @Transactional
    public Workspace saveDraft(UUID appointmentId, ConsultationRequest request) {
        authorization.requireRole("DOCTOR");
        authorization.requirePermission("CONSULTATION_CREATE");
        lockAppointment(appointmentId);
        AppointmentResponse appointment = requireAssignedAppointment(appointmentId, true);
        OpdVisit visit = visits.findByAppointmentId(appointmentId).orElseThrow(() ->
                new ResourceNotFoundException("OPD_VISIT_NOT_FOUND", "OPD visit not found"));
        requireAssignedVisit(appointment, visit);
        if (!"IN_CONSULTATION".equals(visit.getStatus())) {
            throw new BusinessValidationException("CONSULTATION_NOT_STARTED",
                    "Start the consultation before saving clinical details");
        }
        var current = consultations.findByOpdVisitId(visit.getId()).stream()
                .max(Comparator.comparing(item -> item.getCreatedAt() == null
                        ? java.time.Instant.MIN : item.getCreatedAt()))
                .orElseThrow(() -> new ResourceNotFoundException("CONSULTATION_NOT_FOUND",
                        "Consultation not found"));
        if (!List.of("DRAFT", "IN_PROGRESS").contains(current.getStatus())) {
            throw new BusinessValidationException("CONSULTATION_NOT_EDITABLE",
                    "Completed consultation details cannot be changed");
        }
        validateRequest(request);
        ConsultationRequest scopedRequest = scopedRequest(visit, request);
        ConsultationResponse saved = consultationService.update(current.getId(), scopedRequest);
        List<com.hms.modules.clinical.dto.response.ConsultationMedicineResponse> savedMedicines =
                request.medicines() == null ? null
                        : prescriptions.saveConsultationMedicines(visit.getId(), request.medicines(), false);
        return new Workspace(appointments.get(appointmentId), visit.getId(),
                withDetails(saved, visit.getId(), savedMedicines));
    }

    @Transactional
    public Workspace complete(UUID appointmentId) {
        return complete(appointmentId, null);
    }

    @Transactional
    public Workspace complete(UUID appointmentId, ConsultationRequest request) {
        authorization.requireRole("DOCTOR");
        authorization.requirePermission("CONSULTATION_COMPLETE");
        lockAppointment(appointmentId);
        AppointmentResponse appointment = requireAssignedAppointment(appointmentId, true);
        OpdVisit visit = visits.findByAppointmentId(appointmentId).orElseThrow(() ->
                new ResourceNotFoundException("OPD_VISIT_NOT_FOUND", "OPD visit not found"));
        requireAssignedVisit(appointment, visit);
        var current = consultations.findByOpdVisitId(visit.getId()).stream()
                .max(Comparator.comparing(item -> item.getCreatedAt() == null
                        ? java.time.Instant.MIN : item.getCreatedAt()))
                .orElseThrow(() -> new ResourceNotFoundException("CONSULTATION_NOT_FOUND",
                        "Consultation not found"));
        if ("COMPLETED".equals(current.getStatus()) && "COMPLETED".equals(visit.getStatus())
                && "COMPLETED".equals(appointment.status())) {
            ConsultationResponse response = withDetails(
                    com.hms.modules.clinical.mapper.ConsultationMapper.toResponse(current), visit.getId(), null);
            return new Workspace(appointment, visit.getId(),
                    response, prescriptionSnapshot(appointment, visit, response));
        }
        if (!"IN_CONSULTATION".equals(visit.getStatus())) {
            throw new BusinessValidationException("CONSULTATION_NOT_STARTED",
                    "Start the consultation before completing it");
        }
        List<com.hms.modules.clinical.dto.response.ConsultationMedicineResponse> savedMedicines = null;
        if (request != null) {
            validateRequest(request);
            consultationService.update(current.getId(), scopedRequest(visit, request));
            if (request.medicines() != null) {
                savedMedicines = prescriptions.saveConsultationMedicines(
                        visit.getId(), request.medicines(), true);
            }
            createDiagnosticOrders(visit, request);
        }
        ConsultationResponse completed = consultationService.complete(current.getId());
        opdVisits.updateStatus(visit.getId(), "COMPLETED");
        AppointmentResponse completedAppointment = appointments.completeFromDoctorWorkflow(appointmentId);
        ConsultationResponse completedResponse = withDetails(completed, visit.getId(), savedMedicines);
        return new Workspace(completedAppointment, visit.getId(),
                completedResponse, prescriptionSnapshot(completedAppointment, visit, completedResponse));
    }

    private PrescriptionSnapshot prescriptionSnapshot(AppointmentResponse appointment, OpdVisit visit,
            ConsultationResponse consultation) {
        return new PrescriptionSnapshot(
                appointment.id(),
                visit.getId(),
                visit.getPatientId(),
                visit.getBranchId(),
                consultation.medicines().stream().map(medicine -> new PrescriptionMedicineSnapshot(
                        medicine.name(), medicine.dose(), medicine.frequency(), medicine.duration(),
                        medicine.durationUnit(), medicine.foodTiming(), medicine.notes(),
                        medicine.quantity())).toList(),
                consultation.investigations(),
                consultation.advice(),
                consultation.followUp(),
                consultation.completedAt() == null ? visit.getCompletedAt() : consultation.completedAt());
    }

    private ConsultationRequest scopedRequest(OpdVisit visit, ConsultationRequest request) {
        return new ConsultationRequest(visit.getDoctorId(), request.chiefComplaint(),
                request.historyOfPresentIllness(), request.examinationNotes(), request.assessment(),
                request.plan(), "DRAFT", request.investigations(), request.medicines(),
                request.advice(), request.followUp());
    }

    private void validateRequest(ConsultationRequest request) {
        if (request.medicines() != null && request.medicines().stream().anyMatch(item ->
                item == null || item.name() == null || item.name().isBlank()
                        || item.dose() == null || item.dose().isBlank()
                        || item.frequency() == null || item.frequency().isBlank()
                        || item.duration() == null || item.duration() < 1
                        || item.durationUnit() == null || item.durationUnit().isBlank()
                        || item.foodTiming() == null || item.foodTiming().isBlank())) {
            throw new BusinessValidationException("CONSULTATION_MEDICINE_INVALID",
                    "Medicine name, dose, frequency, duration, duration unit, and food timing are required");
        }
        var followUp = request.followUp();
        if (followUp != null && followUp.required()) {
            if (followUp.date() == null || followUp.time() == null) {
                throw new BusinessValidationException("FOLLOW_UP_SCHEDULE_REQUIRED",
                        "A follow-up date and time are required");
            }
            DayOfWeek day = followUp.date().getDayOfWeek();
            if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) {
                throw new BusinessValidationException("FOLLOW_UP_WEEKDAY_REQUIRED",
                        "Follow-up visits are available on weekdays only");
            }
        }
    }

    private ConsultationResponse withDetails(ConsultationResponse response, UUID visitId,
            List<com.hms.modules.clinical.dto.response.ConsultationMedicineResponse> savedMedicines) {
        return new ConsultationResponse(response.id(), response.opdVisitId(), response.doctorId(),
                response.chiefComplaint(), response.historyOfPresentIllness(), response.examinationNotes(),
                response.assessment(), response.plan(), response.status(), response.completedAt(),
                response.amendedAt(), response.createdAt(), response.updatedAt(), response.investigations(),
                savedMedicines == null ? prescriptions.consultationMedicines(visitId) : savedMedicines,
                response.plan(), response.followUp());
    }

    private void createDiagnosticOrders(OpdVisit visit, ConsultationRequest request) {
        List<InvestigationItemRequest> inHouse = request.investigations() == null ? List.of()
                : request.investigations().stream()
                        .filter(item -> "IN_HOUSE".equals(item.source()))
                        .toList();
        LocalDateTime bookingAt = LocalDateTime.now();
        List<LabOrderItemRequest> labItems = inHouse.stream()
                .filter(item -> "LAB".equals(item.modality()))
                .map(item -> new LabOrderItemRequest(item.catalogItemId(), "NORMAL"))
                .toList();
        if (!labItems.isEmpty()) {
            labOrders.create(new LabOrderRequest(visit.getPatientId(), visit.getId(), null,
                    visit.getDoctorId(), "NORMAL", request.assessment(), labItems, bookingAt));
        }
        inHouse.stream().filter(item -> "RADIOLOGY".equals(item.modality()))
                .forEach(item -> radiologyOrders.create(new RadiologyOrderRequest(
                        visit.getPatientId(), visit.getId(), null, item.catalogItemId(),
                        visit.getDoctorId(), "NORMAL", request.assessment(), bookingAt)));
    }

    private AppointmentResponse requireAssignedAppointment(UUID id, boolean lock) {
        UUID organization = authorization.requireOrganizationId();
        UUID branch = authorization.requireBranchId();
        UUID doctorUser = authorization.currentUserId();
        String query = """
                select a.id from appointments a
                join doctor_profiles d on d.id=a.doctor_id
                where a.id=? and a.organization_id=? and a.branch_id=?
                  and d.user_id=? and d.status='ACTIVE'
                  and exists (select 1 from user_branches ub
                      where ub.user_id=d.user_id and ub.organization_id=a.organization_id
                        and ub.branch_id=a.branch_id and ub.status='ACTIVE')
                """ + (lock ? " for update of a" : "");
        if (jdbc.queryForList(query,id,organization,branch,doctorUser).isEmpty()) {
            throw new ResourceNotFoundException("APPOINTMENT_NOT_FOUND", "Appointment not found");
        }
        return appointments.get(id);
    }

    private void requireAssignedVisit(AppointmentResponse appointment, OpdVisit visit) {
        if (!appointment.id().equals(visit.getAppointmentId())
                || !appointment.patientId().equals(visit.getPatientId())
                || !authorization.requireOrganizationId().equals(visit.getOrganizationId())
                || !authorization.requireBranchId().equals(visit.getBranchId())
                || !authorization.currentUserId().equals(visit.getDoctorId())) {
            throw new ResourceNotFoundException("OPD_VISIT_NOT_FOUND", "OPD visit not found");
        }
    }

    private void lockAppointment(UUID appointmentId) {
        jdbc.execute("select pg_advisory_xact_lock(hashtextextended('opd-appointment:"
                + appointmentId + "',0))");
    }
}
