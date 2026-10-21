package com.hms.modules.receptionist.service;

import com.hms.modules.appointment.entity.Appointment;
import com.hms.modules.appointment.repository.AppointmentRepository;
import com.hms.security.AuthorizationService;
import com.hms.modules.patientbilling.entity.PatientBill;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.receptionist.dto.response.DailyWorklistResponse;
import com.hms.modules.receptionist.dto.response.WorklistItemResponse;
import com.hms.modules.receptionist.entity.AdmissionRequest;
import com.hms.modules.receptionist.entity.BedTransferRequest;
import com.hms.modules.receptionist.entity.DischargeClearance;
import com.hms.modules.receptionist.entity.ReceptionistTask;
import com.hms.modules.receptionist.entity.ShiftHandover;
import com.hms.modules.receptionist.repository.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class DailyWorklistService {

    private final AppointmentRepository appointmentRepository;
    private final PatientBillRepository patientBillRepository;
    private final AdmissionRequestRepository admissionRequestRepository;
    private final DischargeClearanceRepository dischargeClearanceRepository;
    private final BedTransferRequestRepository bedTransferRequestRepository;
    private final ReceptionistTaskRepository receptionistTaskRepository;
    private final ShiftHandoverRepository shiftHandoverRepository;
    private final AuthorizationService authorizationService;

    public DailyWorklistService(
            AppointmentRepository appointmentRepository,
            PatientBillRepository patientBillRepository,
            AdmissionRequestRepository admissionRequestRepository,
            DischargeClearanceRepository dischargeClearanceRepository,
            BedTransferRequestRepository bedTransferRequestRepository,
            ReceptionistTaskRepository receptionistTaskRepository,
            ShiftHandoverRepository shiftHandoverRepository,
            AuthorizationService authorizationService) {
        this.appointmentRepository = appointmentRepository;
        this.patientBillRepository = patientBillRepository;
        this.admissionRequestRepository = admissionRequestRepository;
        this.dischargeClearanceRepository = dischargeClearanceRepository;
        this.bedTransferRequestRepository = bedTransferRequestRepository;
        this.receptionistTaskRepository = receptionistTaskRepository;
        this.shiftHandoverRepository = shiftHandoverRepository;
        this.authorizationService = authorizationService;
    }

    @Transactional(readOnly = true)
    public DailyWorklistResponse getWorklist() {
        authorizationService.requirePermission("RECEP_WORKLIST_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();

        Instant startOfDay = LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant();
        Instant endOfDay = LocalDate.now().atTime(23, 59, 59).atZone(java.time.ZoneId.systemDefault()).toInstant();

        DailyWorklistResponse dto = new DailyWorklistResponse();
        dto.setOrganizationId(orgId);
        dto.setBranchId(branchId);

        List<WorklistItemResponse> arrivals = new ArrayList<>();
        var todayAppts = appointmentRepository
                .findByOrganizationIdAndBranchIdAndScheduledStartAtGreaterThanEqualAndScheduledStartAtLessThan(
                        orgId, branchId, startOfDay, endOfDay, PageRequest.of(0, 200));
        for (Appointment a : todayAppts.getContent()) {
            arrivals.add(toWorklistItem("APPOINTMENT", a.getId(), "Appointment: " + a.getId(),
                    a.getPatientId(), a.getStatus(), null, a.getScheduledStartAt(), a.getCreatedAt()));
        }
        dto.setArrivals(arrivals);

        List<WorklistItemResponse> pendingCheckIns = new ArrayList<>();
        for (Appointment a : todayAppts.getContent()) {
            if ("SCHEDULED".equals(a.getStatus())) {
                pendingCheckIns.add(toWorklistItem("CHECK_IN", a.getId(), "Check-in required",
                        a.getPatientId(), "PENDING", null, a.getScheduledStartAt(), a.getCreatedAt()));
            }
        }
        dto.setPendingCheckIns(pendingCheckIns);

        List<WorklistItemResponse> pendingAppointments = new ArrayList<>();
        for (Appointment a : todayAppts.getContent()) {
            if ("WAITING".equals(a.getStatus())) {
                pendingAppointments.add(toWorklistItem("APPOINTMENT", a.getId(), "Consultation pending",
                        a.getPatientId(), "WAITING", null, a.getScheduledStartAt(), a.getCreatedAt()));
            }
        }
        dto.setPendingAppointments(pendingAppointments);

        List<WorklistItemResponse> pendingAdmissions = new ArrayList<>();
        List<AdmissionRequest> admissionReqs = admissionRequestRepository
                .findByOrganizationIdAndBranchIdAndStatus(
                        orgId, branchId, AdmissionRequestService.STATUS_PENDING_APPROVAL,
                        PageRequest.of(0, 100)).getContent();
        for (AdmissionRequest ar : admissionReqs) {
            pendingAdmissions.add(toWorklistItem("ADMISSION_REQUEST", ar.getId(),
                    "Admission approval pending", ar.getPatientId(),
                    AdmissionRequestService.STATUS_PENDING_APPROVAL, null, null, ar.getCreatedAt()));
        }
        dto.setPendingAdmissions(pendingAdmissions);

        List<WorklistItemResponse> pendingDischarges = new ArrayList<>();
        List<DischargeClearance> clearances = dischargeClearanceRepository
                .findByOrganizationIdAndBranchId(orgId, branchId).stream()
                .filter(c -> "PENDING".equals(c.getStatus())).toList();
        for (DischargeClearance dc : clearances) {
            pendingDischarges.add(toWorklistItem("DISCHARGE_CLEARANCE", dc.getId(),
                    "Discharge clearance: " + dc.getClearanceType(), null,
                    "PENDING", null, null, dc.getCreatedAt()));
        }
        dto.setPendingDischarges(pendingDischarges);

        List<WorklistItemResponse> pendingPayments = new ArrayList<>();
        var bills = patientBillRepository.search(null, "ISSUED", branchId, PageRequest.of(0, 200));
        for (PatientBill b : bills.getContent()) {
            if (b.getOutstandingAmount() != null && b.getOutstandingAmount().doubleValue() > 0) {
                pendingPayments.add(toWorklistItem("PAYMENT", b.getId(),
                        "Outstanding balance", b.getPatientId(),
                        "PENDING", null, null, b.getCreatedAt()));
            }
        }
        dto.setPendingPayments(pendingPayments);

        List<WorklistItemResponse> transferRequests = new ArrayList<>();
        List<BedTransferRequest> transfers = bedTransferRequestRepository
                .findByOrganizationIdAndBranchId(orgId, branchId, PageRequest.of(0, 100)).getContent().stream()
                .filter(t -> "PENDING".equals(t.getStatus())).toList();
        for (BedTransferRequest tr : transfers) {
            transferRequests.add(toWorklistItem("TRANSFER", tr.getId(),
                    "Bed transfer pending", null, "PENDING", null, null, tr.getCreatedAt()));
        }
        dto.setTransferRequests(transferRequests);

        List<WorklistItemResponse> tasks = new ArrayList<>();
        List<ReceptionistTask> pendingTasks = receptionistTaskRepository
                .findByOrganizationIdAndBranchId(orgId, branchId, PageRequest.of(0, 100)).getContent().stream()
                .filter(t -> "PENDING".equals(t.getStatus())).toList();
        for (ReceptionistTask t : pendingTasks) {
            tasks.add(toWorklistItem("TASK", t.getId(), t.getTitle(), t.getPatientId(),
                    t.getStatus(), t.getPriority(), t.getDueAt(), t.getCreatedAt()));
        }
        dto.setReceptionistTasks(tasks);

        List<WorklistItemResponse> handoverReminders = new ArrayList<>();
        List<ShiftHandover> handovers = shiftHandoverRepository
                .findByOrganizationIdAndBranchIdAndShiftDate(orgId, branchId, LocalDate.now());
        for (ShiftHandover h : handovers) {
            if ("PENDING".equals(h.getStatus())) {
                handoverReminders.add(toWorklistItem("HANDOVER", h.getId(),
                        "Shift handover pending", null, "PENDING", null, null, h.getCreatedAt()));
            }
        }
        dto.setHandoverReminders(handoverReminders);

        return dto;
    }

    private WorklistItemResponse toWorklistItem(String type, UUID id, String title,
                                                 UUID patientId, String status, String priority,
                                                 Instant dueAt, Instant createdAt) {
        WorklistItemResponse item = new WorklistItemResponse();
        item.setItemType(type);
        item.setId(id);
        item.setTitle(title);
        item.setPatientId(patientId);
        item.setStatus(status);
        item.setPriority(priority);
        item.setDueAt(dueAt != null ? dueAt.atZone(java.time.ZoneId.systemDefault()).toLocalDateTime() : null);
        item.setCreatedAt(createdAt != null ? createdAt.atZone(java.time.ZoneId.systemDefault()).toLocalDateTime() : null);
        return item;
    }
}
