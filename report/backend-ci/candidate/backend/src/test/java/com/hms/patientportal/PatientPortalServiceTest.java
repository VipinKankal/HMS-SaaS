package com.hms.modules.patientportal;


import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.appointment.entity.Appointment;
import com.hms.modules.appointment.repository.AppointmentRepository;
import com.hms.modules.clinical.entity.Prescription;
import com.hms.modules.clinical.repository.PrescriptionRepository;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.document.entity.Document;
import com.hms.modules.document.repository.DocumentRepository;
import com.hms.modules.laboratory.entity.LabOrder;
import com.hms.modules.laboratory.repository.LabOrderRepository;
import com.hms.modules.opd.entity.OpdVisit;
import com.hms.modules.opd.repository.OpdVisitRepository;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.modules.patientbilling.entity.PatientBill;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.patientportal.entity.PortalSession;
import com.hms.modules.patientportal.service.PatientPortalService;
@ExtendWith(MockitoExtension.class)
class PatientPortalServiceTest {

    private static <T> T entity(Class<T> type) {
        return BeanUtils.instantiateClass(type);
    }

    @Mock
    private PatientRepository patientRepository;
    @Mock
    private AppointmentRepository appointmentRepository;
    @Mock
    private OpdVisitRepository opdVisitRepository;
    @Mock
    private PrescriptionRepository prescriptionRepository;
    @Mock
    private LabOrderRepository labOrderRepository;
    @Mock
    private PatientBillRepository patientBillRepository;
    @Mock
    private DocumentRepository documentRepository;

    private PatientPortalService service() {
        return new PatientPortalService(
                patientRepository, appointmentRepository, opdVisitRepository, prescriptionRepository,
                labOrderRepository, patientBillRepository, documentRepository);
    }

    private static PortalSession session(UUID patientId, UUID organizationId) {
        return new PortalSession("token", UUID.randomUUID(), patientId, organizationId);
    }

    private static Patient patient(UUID id) {
        Patient patient = entity(Patient.class);
        patient.setId(id);
        patient.setUhid("HMS-0001");
        patient.setFirstName("Asha");
        patient.setLastName("Kumar");
        patient.setDateOfBirth(LocalDate.of(1990, 1, 1));
        patient.setStatus("ACTIVE");
        return patient;
    }

    @Test
    void profileReturnsPatientScopedToSession() {
        UUID patientId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID(); Patient scoped = patient(patientId); scoped.setOrganizationId(organizationId); when(patientRepository.findById(patientId)).thenReturn(Optional.of(scoped));

        PortalViews.Profile profile = service().profile(session(patientId, organizationId));

        assertEquals(patientId, profile.patientId());
        assertEquals("HMS-0001", profile.uhid());
        assertEquals("Asha", profile.firstName());
        verify(patientRepository).findById(patientId);
    }

    @Test
    void profileThrowsNotFoundWhenPatientMissing() {
        UUID patientId = UUID.randomUUID();
        when(patientRepository.findById(patientId)).thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> service().profile(session(patientId, UUID.randomUUID())));

        assertEquals("PATIENT_NOT_FOUND", exception.getCode());
    }

    @Test
    void appointmentsAreQueriedBySessionPatientOnly() {
        UUID patientId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        Appointment appointment = entity(Appointment.class);
        appointment.setId(UUID.randomUUID());
        appointment.setAppointmentNumber("APT-001");
        appointment.setScheduledStartAt(Instant.now());
        appointment.setScheduledEndAt(Instant.now().plusSeconds(1800));
        appointment.setStatus("SCHEDULED");
        appointment.setReason("Follow up");
        when(appointmentRepository.findByPatientIdAndOrganizationId(eq(patientId), eq(organizationId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(appointment)));

        PortalSession portal = session(patientId, organizationId);
        var result = service().appointments(portal, 0, 20);

        assertEquals(1, result.content().size());
        assertEquals("APT-001", result.content().get(0).appointmentNumber());
        verify(appointmentRepository).findByPatientIdAndOrganizationId(eq(patientId), eq(organizationId), any(Pageable.class));
    }

    @Test
    void visitsAreQueriedBySessionPatientOnly() {
        UUID patientId = UUID.randomUUID();
        OpdVisit visit = entity(OpdVisit.class);
        visit.setId(UUID.randomUUID());
        visit.setVisitNumber("OPD-001");
        visit.setStatus("COMPLETED");
        visit.setCheckInAt(Instant.now());
        when(opdVisitRepository.findByPatientIdAndOrganizationId(eq(patientId), any(UUID.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(visit)));

        var result = service().visits(session(patientId, UUID.randomUUID()), 0, 20);

        assertEquals(1, result.content().size());
        assertEquals("OPD-001", result.content().get(0).visitNumber());
        verify(opdVisitRepository).findByPatientIdAndOrganizationId(eq(patientId), any(UUID.class), any(Pageable.class));
    }

    @Test
    void prescriptionsAreQueriedBySessionPatientOnly() {
        UUID patientId = UUID.randomUUID();
        Prescription prescription = entity(Prescription.class);
        prescription.setId(UUID.randomUUID());
        prescription.setPrescriptionNumber("RX-001");
        prescription.setStatus("ACTIVE"); UUID organizationId = UUID.randomUUID();
        prescription.setPrescribedAt(Instant.now());
        when(prescriptionRepository.findPortalPrescriptions(patientId, organizationId)).thenReturn(List.of(prescription));

        var result = service().prescriptions(session(patientId, organizationId));

        assertEquals(1, result.size());
        assertEquals("RX-001", result.get(0).prescriptionNumber());
        verify(prescriptionRepository).findPortalPrescriptions(patientId, organizationId);
    }

    @Test
    void labOrdersAreQueriedBySessionPatientOnly() {
        UUID patientId = UUID.randomUUID();
        LabOrder order = entity(LabOrder.class);
        order.setId(UUID.randomUUID());
        order.setOrderNumber("LAB-001");
        order.setStatus("IN_PROGRESS");
        order.setPriority("ROUTINE");
        order.setOrderedAt(Instant.now());
        when(labOrderRepository.findByPatientIdAndOrganizationIdOrderByCreatedAtDesc(eq(patientId), any(UUID.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(order)));

        var result = service().labOrders(session(patientId, UUID.randomUUID()), 0, 20);

        assertEquals(1, result.content().size());
        assertEquals("LAB-001", result.content().get(0).orderNumber());
        verify(labOrderRepository).findByPatientIdAndOrganizationIdOrderByCreatedAtDesc(eq(patientId), any(UUID.class), any(Pageable.class));
    }

    @Test
    void billsAreQueriedBySessionPatientOnly() {
        UUID patientId = UUID.randomUUID();
        PatientBill bill = entity(PatientBill.class);
        bill.setId(UUID.randomUUID());
        bill.setBillNumber("BILL-001");
        bill.setStatus("PARTIALLY_PAID");
        bill.setGrandTotal(java.math.BigDecimal.valueOf(1200));
        bill.setPaidAmount(java.math.BigDecimal.valueOf(500));
        bill.setOutstandingAmount(java.math.BigDecimal.valueOf(700));
        when(patientBillRepository.findByPatientIdAndOrganizationIdOrderByCreatedAtDesc(eq(patientId), any(UUID.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(bill)));

        var result = service().bills(session(patientId, UUID.randomUUID()), 0, 20);

        assertEquals(1, result.content().size());
        assertEquals("BILL-001", result.content().get(0).billNumber());
        verify(patientBillRepository).findByPatientIdAndOrganizationIdOrderByCreatedAtDesc(eq(patientId), any(UUID.class), any(Pageable.class));
    }

    @Test
    void documentsAreScopedToSessionPatientAndOrganizationAndOnlyActive() {
        UUID patientId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        Document active = entity(Document.class);
        active.setId(UUID.randomUUID());
        active.setTitle("Discharge Summary");
        active.setFileName("summary.pdf");
        active.setMimeType("application/pdf");
        active.setFileSize(1024L);
        active.setStatus("ACTIVE"); active.setVisibility("PATIENT");
        active.setCreatedAt(Instant.now());
        Document archived = entity(Document.class);
        archived.setId(UUID.randomUUID());
        archived.setTitle("Old Scan");
        archived.setStatus("ARCHIVED");
        when(documentRepository.findByPatientIdAndOrganizationIdOrderByCreatedAtDesc(patientId, organizationId))
                .thenReturn(List.of(active, archived));

        var result = service().documents(session(patientId, organizationId));

        assertEquals(1, result.size());
        assertEquals("Discharge Summary", result.get(0).title());
        verify(documentRepository).findByPatientIdAndOrganizationIdOrderByCreatedAtDesc(patientId, organizationId);
    }
}