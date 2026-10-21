package com.hms.modules.patientportal.service;


import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;

import com.hms.modules.appointment.repository.AppointmentRepository;
import com.hms.modules.clinical.repository.PrescriptionRepository;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.modules.document.repository.DocumentRepository;
import com.hms.modules.laboratory.repository.LabOrderRepository;
import com.hms.modules.opd.repository.OpdVisitRepository;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.patientportal.entity.PortalSession;
import com.hms.modules.patientportal.PortalViews;
/**
 * Self-service portal reads. Every query is derived from the authenticated
 * {@link PortalSession} patient id and organization id, so a portal account can
 * only ever see its own patient's data.
 */
@Service
public class PatientPortalService {

    private final PatientRepository patientRepository;
    private final AppointmentRepository appointmentRepository;
    private final OpdVisitRepository opdVisitRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final LabOrderRepository labOrderRepository;
    private final PatientBillRepository patientBillRepository;
    private final DocumentRepository documentRepository;

    public PatientPortalService(PatientRepository patientRepository,
                                AppointmentRepository appointmentRepository,
                                OpdVisitRepository opdVisitRepository,
                                PrescriptionRepository prescriptionRepository,
                                LabOrderRepository labOrderRepository,
                                PatientBillRepository patientBillRepository,
                                DocumentRepository documentRepository) {
        this.patientRepository = patientRepository;
        this.appointmentRepository = appointmentRepository;
        this.opdVisitRepository = opdVisitRepository;
        this.prescriptionRepository = prescriptionRepository;
        this.labOrderRepository = labOrderRepository;
        this.patientBillRepository = patientBillRepository;
        this.documentRepository = documentRepository;
    }

    public PortalViews.Profile profile(PortalSession session) {
        var patient = patientRepository.findById(session.patientId())
                .filter(item -> session.organizationId().equals(item.getOrganizationId()))
                .orElseThrow(() -> new ResourceNotFoundException("PATIENT_NOT_FOUND", "Patient not found"));
        return new PortalViews.Profile(
                patient.getId(),
                patient.getUhid(),
                patient.getFirstName(),
                patient.getMiddleName(),
                patient.getLastName(),
                string(patient.getDateOfBirth()),
                patient.getStatus());
    }

    public PageResponse<PortalViews.Appointment> appointments(PortalSession session, int page, int size) {
        var result = appointmentRepository.findByPatientIdAndOrganizationId(session.patientId(), session.organizationId(), PageRequests.of(page, size))
                .map(item -> new PortalViews.Appointment(
                        item.getId(), item.getAppointmentNumber(), item.getScheduledStartAt(),
                        item.getScheduledEndAt(), item.getStatus(), item.getReason()));
        return PageResponse.from(result, Function.identity());
    }

    public PageResponse<PortalViews.Visit> visits(PortalSession session, int page, int size) {
        var result = opdVisitRepository.findByPatientIdAndOrganizationId(session.patientId(), session.organizationId(), PageRequests.of(page, size))
                .map(item -> new PortalViews.Visit(
                        item.getId(), item.getVisitNumber(), item.getStatus(), item.getCheckInAt(),
                        item.getCompletedAt(), item.getCreatedAt()));
        return PageResponse.from(result, Function.identity());
    }

    public List<PortalViews.Prescription> prescriptions(PortalSession session) {
        return prescriptionRepository.findPortalPrescriptions(session.patientId(), session.organizationId()).stream()
                .map(item -> new PortalViews.Prescription(
                        item.getId(), item.getPrescriptionNumber(), item.getStatus(),
                        item.getNotes(), item.getPrescribedAt()))
                .toList();
    }

    public PageResponse<PortalViews.LabOrder> labOrders(PortalSession session, int page, int size) {
        var result = labOrderRepository.findByPatientIdAndOrganizationIdOrderByCreatedAtDesc(session.patientId(), session.organizationId(), PageRequests.of(page, size))
                .map(item -> new PortalViews.LabOrder(
                        item.getId(), item.getOrderNumber(), item.getStatus(),
                        item.getPriority(), item.getOrderedAt()));
        return PageResponse.from(result, Function.identity());
    }

    public PageResponse<PortalViews.Bill> bills(PortalSession session, int page, int size) {
        var result = patientBillRepository.findByPatientIdAndOrganizationIdOrderByCreatedAtDesc(session.patientId(), session.organizationId(), PageRequests.of(page, size))
                .map(item -> new PortalViews.Bill(
                        item.getId(), item.getBillNumber(), item.getStatus(), item.getGrandTotal(),
                        item.getPaidAmount(), item.getOutstandingAmount(), item.getIssuedAt()));
        return PageResponse.from(result, Function.identity());
    }

    public List<PortalViews.Document> documents(PortalSession session) {
        return documentRepository.findByPatientIdAndOrganizationIdOrderByCreatedAtDesc(
                        session.patientId(), session.organizationId()).stream()
                .filter(item -> "ACTIVE".equals(item.getStatus()))
                .filter(item -> "PATIENT".equals(item.getVisibility()))
                .map(item -> new PortalViews.Document(
                        item.getId(), item.getTitle(), item.getFileName(), item.getMimeType(),
                        item.getFileSize(), item.getStatus(), item.getCreatedAt()))
                .toList();
    }

    private static String string(LocalDate date) {
        return date == null ? null : date.toString();
    }
}
