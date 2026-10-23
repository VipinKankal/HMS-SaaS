package com.hms.roles.receptionist.dashboard.service;

import com.hms.modules.receptionist.service.AdmissionRequestService;

import com.hms.modules.appointment.entity.Appointment;
import com.hms.modules.appointment.repository.AppointmentRepository;
import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.security.AuthorizationService;
import com.hms.modules.doctor.entity.DoctorProfile;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
import com.hms.modules.ipd.repository.BedRepository;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.receptionist.dto.response.DoctorQueueSummary;
import com.hms.roles.receptionist.dashboard.dto.ReceptionistDashboardResponse;
import com.hms.modules.receptionist.dto.response.TodayArrival;
import com.hms.modules.receptionist.repository.AdmissionRequestRepository;
import com.hms.modules.receptionist.entity.DischargeClearance;
import com.hms.modules.receptionist.repository.DischargeClearanceRepository;
import com.hms.modules.receptionist.repository.ReceptionistTaskRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class ReceptionistDashboardService {

    private final AppointmentRepository appointmentRepository;
    private final PatientBillRepository patientBillRepository;
    private final BedRepository bedRepository;
    private final AdmissionRequestRepository admissionRequestRepository;
    private final DischargeClearanceRepository dischargeClearanceRepository;
    private final ReceptionistTaskRepository receptionistTaskRepository;
    private final DoctorProfileRepository doctorRepository;
    private final BranchRepository branchRepository;
    private final AuthorizationService authorizationService;

    public ReceptionistDashboardService(
            AppointmentRepository appointmentRepository,
            PatientBillRepository patientBillRepository,
            BedRepository bedRepository,
            AdmissionRequestRepository admissionRequestRepository,
            DischargeClearanceRepository dischargeClearanceRepository,
            ReceptionistTaskRepository receptionistTaskRepository,
            DoctorProfileRepository doctorRepository,
            BranchRepository branchRepository,
            AuthorizationService authorizationService) {
        this.appointmentRepository = appointmentRepository;
        this.patientBillRepository = patientBillRepository;
        this.bedRepository = bedRepository;
        this.admissionRequestRepository = admissionRequestRepository;
        this.dischargeClearanceRepository = dischargeClearanceRepository;
        this.receptionistTaskRepository = receptionistTaskRepository;
        this.doctorRepository = doctorRepository;
        this.branchRepository = branchRepository;
        this.authorizationService = authorizationService;
    }

    @Transactional(readOnly = true)
    public ReceptionistDashboardResponse getDashboard() {
        authorizationService.requirePermission("RECEP_DASHBOARD_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();

        Instant startOfDay = LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant();
        Instant endOfDay = LocalDate.now().atTime(23, 59, 59).atZone(java.time.ZoneId.systemDefault()).toInstant();

        ReceptionistDashboardResponse dto = new ReceptionistDashboardResponse();
        dto.setOrganizationId(orgId);
        dto.setBranchId(branchId);

        Branch branch = branchRepository.findById(branchId).orElse(null);
        dto.setBranchName(branch != null ? branch.getName() : null);

        var todayAppts = appointmentRepository
                .findByOrganizationIdAndBranchIdAndScheduledStartAtGreaterThanEqualAndScheduledStartAtLessThan(
                        orgId, branchId, startOfDay, endOfDay, PageRequest.of(0, 200));

        dto.setTodayAppointments((int) todayAppts.getTotalElements());

        long checkedIn = todayAppts.getContent().stream()
                .filter(a -> "CHECKED_IN".equals(a.getStatus())).count();
        long waiting = todayAppts.getContent().stream()
                .filter(a -> "WAITING".equals(a.getStatus())).count();
        dto.setCheckedInPatients((int) checkedIn);
        dto.setWaitingPatients((int) waiting);

        var bills = patientBillRepository.search(null, "ISSUED", branchId, PageRequest.of(0, 200));
        long pendingPayments = bills.getContent().stream()
                .filter(b -> b.getOutstandingAmount() != null && b.getOutstandingAmount().doubleValue() > 0)
                .count();
        dto.setPendingPayments((int) pendingPayments);

        var beds = bedRepository.searchByOrgAndBranch(orgId, branchId, null, null, "AVAILABLE", PageRequest.of(0, 500));
        dto.setAvailableBeds((int) beds.getTotalElements());

        var pendingReqs = admissionRequestRepository
                .findByOrganizationIdAndBranchIdAndStatus(
                        orgId, branchId, AdmissionRequestService.STATUS_PENDING_APPROVAL,
                        PageRequest.of(0, 1));
        dto.setPendingAdmissionRequests((int) pendingReqs.getTotalElements());

        List<DischargeClearance> pendingClearances = dischargeClearanceRepository
                .findByOrganizationIdAndBranchId(orgId, branchId).stream()
                .filter(c -> "PENDING".equals(c.getStatus())).toList();
        dto.setPendingDischargeClearances(pendingClearances.size());

        var pendingTasks = receptionistTaskRepository
                .findByOrganizationIdAndBranchId(orgId, branchId, PageRequest.of(0, 200));
        dto.setPendingTasks((int) pendingTasks.getContent().stream()
                .filter(t -> "PENDING".equals(t.getStatus())).count());

        List<DoctorProfile> doctors = doctorRepository.findAll();
        List<DoctorQueueSummary> doctorQueues = new ArrayList<>();
        for (DoctorProfile doc : doctors) {
            DoctorQueueSummary summary = buildDoctorQueueSummary(doc, todayAppts.getContent());
            doctorQueues.add(summary);
        }
        dto.setDoctorQueues(doctorQueues);

        List<TodayArrival> arrivals = new ArrayList<>();
        for (Appointment appt : todayAppts.getContent()) {
            TodayArrival ta = new TodayArrival();
            ta.setAppointmentId(appt.getId());
            ta.setPatientId(appt.getPatientId());
            ta.setAppointmentTime(appt.getScheduledStartAt() != null ? appt.getScheduledStartAt().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime() : null);
            ta.setStatus(appt.getStatus());
            arrivals.add(ta);
        }
        dto.setTodayArrivals(arrivals);

        return dto;
    }

    private DoctorQueueSummary buildDoctorQueueSummary(DoctorProfile doc, List<Appointment> todayAppts) {
        DoctorQueueSummary summary = new DoctorQueueSummary();
        summary.setDoctorId(doc.getId());
        summary.setDoctorName(doc.getSpecialization() != null ? doc.getSpecialization() : "Doctor");

        List<Appointment> docAppts = todayAppts.stream()
                .filter(a -> doc.getId().equals(a.getDoctorId()))
                .toList();

        long consulting = docAppts.stream()
                .filter(a -> "CONSULTING".equals(a.getStatus())).count();
        long waiting = docAppts.stream()
                .filter(a -> "WAITING".equals(a.getStatus())).count();

        summary.setDutyStatus(consulting > 0 ? "CONSULTING" : waiting > 0 ? "WAITING" : "OFF_DUTY");
        summary.setWaitingCount((int) waiting);
        summary.setEstimatedWaitMinutes((int) waiting * 15);

        return summary;
    }
}
