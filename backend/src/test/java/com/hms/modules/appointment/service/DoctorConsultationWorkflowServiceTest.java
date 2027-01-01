package com.hms.modules.appointment.service;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.exception.AuthorizationException;
import com.hms.modules.appointment.dto.response.AppointmentResponse;
import com.hms.modules.clinical.dto.request.ConsultationRequest;
import com.hms.modules.clinical.dto.request.ConsultationFollowUpRequest;
import com.hms.modules.clinical.dto.request.ConsultationMedicineRequest;
import com.hms.modules.clinical.dto.request.InvestigationItemRequest;
import com.hms.modules.clinical.dto.response.ConsultationResponse;
import com.hms.modules.clinical.dto.response.ConsultationMedicineResponse;
import com.hms.modules.clinical.entity.Consultation;
import com.hms.modules.clinical.repository.ConsultationRepository;
import com.hms.modules.clinical.service.ConsultationService;
import com.hms.modules.clinical.service.PrescriptionService;
import com.hms.modules.laboratory.service.LabOrderService;
import com.hms.modules.opd.entity.OpdVisit;
import com.hms.modules.opd.repository.OpdVisitRepository;
import com.hms.modules.opd.service.OpdVisitService;
import com.hms.modules.radiology.service.RadiologyOrderService;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DoctorConsultationWorkflowServiceTest {
    private final UUID organizationId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();
    private final UUID doctorUserId = UUID.randomUUID();
    private final UUID patientId = UUID.randomUUID();
    private final UUID appointmentId = UUID.randomUUID();
    private final UUID visitId = UUID.randomUUID();
    private final UUID consultationId = UUID.randomUUID();
    private final AuthorizationService authorization = mock(AuthorizationService.class);
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final AppointmentService appointments = mock(AppointmentService.class);
    private final OpdVisitRepository visits = mock(OpdVisitRepository.class);
    private final OpdVisitService opdVisits = mock(OpdVisitService.class);
    private final ConsultationRepository consultations = mock(ConsultationRepository.class);
    private final ConsultationService consultationService = mock(ConsultationService.class);
    private final PrescriptionService prescriptions = mock(PrescriptionService.class);
    private final LabOrderService labOrders = mock(LabOrderService.class);
    private final RadiologyOrderService radiologyOrders = mock(RadiologyOrderService.class);
    private final DoctorConsultationWorkflowService service = new DoctorConsultationWorkflowService(
            authorization,jdbc,appointments,visits,opdVisits,consultations,consultationService,
            prescriptions,labOrders,radiologyOrders);

    @BeforeEach
    void setUp() {
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(authorization.requireBranchId()).thenReturn(branchId);
        when(authorization.currentUserId()).thenReturn(doctorUserId);
        when(jdbc.queryForList(anyString(), any(Object[].class)))
                .thenReturn(List.of(Map.of("id",appointmentId)));
    }

    @Test
    void startCreatesExistingConsultationAndAdvancesAppointmentAndVisit() {
        OpdVisit visit = visit("REGISTERED");
        when(appointments.get(appointmentId)).thenReturn(appointment("WAITING"),appointment("IN_CONSULTATION"));
        when(appointments.startFromDoctorWorkflow(appointmentId,"IN_CONSULTATION"))
                .thenReturn(appointment("IN_CONSULTATION"));
        when(visits.findByAppointmentId(appointmentId)).thenReturn(Optional.of(visit));
        when(consultations.findByOpdVisitId(visitId)).thenReturn(List.of());
        when(consultationService.create(eq(visitId),any()))
                .thenReturn(consultation("DRAFT"));

        var result=service.start(appointmentId);

        assertThat(result.appointment().status()).isEqualTo("IN_CONSULTATION");
        assertThat(result.consultation().status()).isEqualTo("DRAFT");
        verify(opdVisits).startFromDoctorWorkflow(visitId);
        verify(consultationService).create(eq(visitId),any());
    }

    @Test
    void startAutomaticallyChecksInAnUncheckedAppointmentBeforeCreatingItsVisit() {
        OpdVisit visit = visit("REGISTERED");
        when(appointments.get(appointmentId)).thenReturn(appointment("BOOKED"), appointment("IN_CONSULTATION"));
        when(appointments.autoCheckInFromDoctorWorkflow(appointmentId))
                .thenReturn(appointment("CHECKED_IN"));
        when(appointments.startFromDoctorWorkflow(appointmentId, "WAITING"))
                .thenReturn(appointment("WAITING"));
        when(appointments.startFromDoctorWorkflow(appointmentId, "IN_CONSULTATION"))
                .thenReturn(appointment("IN_CONSULTATION"));
        when(visits.findByAppointmentId(appointmentId))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(visit))
                .thenReturn(Optional.of(visit));
        when(consultations.findByOpdVisitId(visitId)).thenReturn(List.of());
        when(consultationService.create(eq(visitId), any())).thenReturn(consultation("DRAFT"));

        var result = service.start(appointmentId);

        assertThat(result.appointment().status()).isEqualTo("IN_CONSULTATION");
        verify(appointments).autoCheckInFromDoctorWorkflow(appointmentId);
        verify(opdVisits).createCheckedInAppointmentVisit(any());
        verify(opdVisits).startFromDoctorWorkflow(visitId);
    }

    @Test
    void loadingAnUncheckedConsultationAutomaticallyChecksInAndCreatesTheReceptionVisit() {
        OpdVisit visit = visit("REGISTERED");
        when(appointments.get(appointmentId))
                .thenReturn(appointment("BOOKED"), appointment("CHECKED_IN"));
        when(appointments.autoCheckInFromDoctorWorkflow(appointmentId))
                .thenReturn(appointment("CHECKED_IN"));
        when(visits.findByAppointmentId(appointmentId))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(visit))
                .thenReturn(Optional.of(visit));
        when(consultationService.listByVisit(visitId)).thenReturn(List.of());

        var workspace = service.get(appointmentId);

        assertThat(workspace.appointment().status()).isEqualTo("CHECKED_IN");
        verify(appointments).autoCheckInFromDoctorWorkflow(appointmentId);
        verify(opdVisits).createCheckedInAppointmentVisit(any());
    }

    @Test
    void startRequiresConsultationCreatePermissionBeforeAccessingAppointmentData() {
        doThrow(new AuthorizationException("ACCESS_DENIED",
                "Missing required permission: CONSULTATION_CREATE"))
                .when(authorization).requirePermission("CONSULTATION_CREATE");

        assertThatThrownBy(() -> service.start(appointmentId))
                .isInstanceOf(AuthorizationException.class)
                .hasMessageContaining("CONSULTATION_CREATE");

        verify(authorization).requireRole("DOCTOR");
        verify(authorization).requirePermission("CONSULTATION_CREATE");
        verifyNoInteractions(jdbc, appointments, visits, opdVisits, consultations, consultationService);
    }

    @Test
    void startRejectsCancelledAndCompletedAppointmentsWithoutCheckingThemIn() {
        for (String status : List.of("CANCELLED", "COMPLETED")) {
            when(appointments.get(appointmentId)).thenReturn(appointment(status));

            assertThatThrownBy(() -> service.start(appointmentId))
                    .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                    .hasMessageContaining("cannot be started");
        }

        verify(appointments, never()).autoCheckInFromDoctorWorkflow(appointmentId);
        verifyNoInteractions(visits, consultations, consultationService, opdVisits);
    }

    @Test
    void getRequiresAppointmentViewAndDelegatesConsultationReadToOpdViewGuardedService() {
        OpdVisit visit = visit("IN_CONSULTATION");
        when(appointments.get(appointmentId)).thenReturn(appointment("IN_CONSULTATION"));
        when(visits.findByAppointmentId(appointmentId)).thenReturn(Optional.of(visit));
        when(consultationService.listByVisit(visitId)).thenReturn(List.of(consultation("DRAFT")));

        var result = service.get(appointmentId);

        assertThat(result.appointment().id()).isEqualTo(appointmentId);
        assertThat(result.opdVisitId()).isEqualTo(visitId);
        assertThat(result.consultation().status()).isEqualTo("DRAFT");
        verify(authorization).requireRole("DOCTOR");
        verify(authorization).requirePermission("APPOINTMENT_VIEW");
        verify(consultationService).listByVisit(visitId);
    }

    @Test
    void getPropagatesOpdViewAuthorizationFailureFromConsultationService() {
        OpdVisit visit = visit("IN_CONSULTATION");
        when(appointments.get(appointmentId)).thenReturn(appointment("IN_CONSULTATION"));
        when(visits.findByAppointmentId(appointmentId)).thenReturn(Optional.of(visit));
        when(consultationService.listByVisit(visitId)).thenThrow(
                new AuthorizationException("ACCESS_DENIED", "Missing required permission: OPD_VIEW"));

        assertThatThrownBy(() -> service.get(appointmentId))
                .isInstanceOf(AuthorizationException.class)
                .hasMessageContaining("OPD_VIEW");
    }

    @Test
    void saveDraftRequiresConsultationCreatePermissionBeforeAccessingAppointmentData() {
        doThrow(new AuthorizationException("ACCESS_DENIED",
                "Missing required permission: CONSULTATION_CREATE"))
                .when(authorization).requirePermission("CONSULTATION_CREATE");

        assertThatThrownBy(() -> service.saveDraft(appointmentId, new ConsultationRequest(
                doctorUserId, "Pain", null, null, null, null, "DRAFT", List.of())))
                .isInstanceOf(AuthorizationException.class)
                .hasMessageContaining("CONSULTATION_CREATE");

        verify(authorization).requireRole("DOCTOR");
        verify(authorization).requirePermission("CONSULTATION_CREATE");
        verifyNoInteractions(jdbc, appointments, visits, opdVisits, consultations, consultationService);
    }

    @Test
    void completeRequiresConsultationCompletePermissionBeforeAccessingAppointmentData() {
        doThrow(new AuthorizationException("ACCESS_DENIED",
                "Missing required permission: CONSULTATION_COMPLETE"))
                .when(authorization).requirePermission("CONSULTATION_COMPLETE");

        assertThatThrownBy(() -> service.complete(appointmentId))
                .isInstanceOf(AuthorizationException.class)
                .hasMessageContaining("CONSULTATION_COMPLETE");

        verify(authorization).requireRole("DOCTOR");
        verify(authorization).requirePermission("CONSULTATION_COMPLETE");
        verifyNoInteractions(jdbc, appointments, visits, opdVisits, consultations, consultationService);
    }

    @Test
    void completeUsesExistingEncounterAndPersistsBothWorkflowStatuses() {
        OpdVisit visit = visit("IN_CONSULTATION");
        Consultation encounter = new Consultation();
        encounter.setId(consultationId);
        encounter.setOpdVisitId(visitId);
        encounter.setStatus("DRAFT");
        encounter.setCreatedAt(Instant.now());
        when(appointments.get(appointmentId))
                .thenReturn(appointment("IN_CONSULTATION"),appointment("COMPLETED"));
        when(visits.findByAppointmentId(appointmentId)).thenReturn(Optional.of(visit));
        when(consultations.findByOpdVisitId(visitId)).thenReturn(List.of(encounter));
        when(consultationService.complete(consultationId)).thenReturn(consultation("COMPLETED"));
        when(appointments.completeFromDoctorWorkflow(appointmentId)).thenReturn(appointment("COMPLETED"));

        var result=service.complete(appointmentId);

        assertThat(result.appointment().status()).isEqualTo("COMPLETED");
        assertThat(result.consultation().status()).isEqualTo("COMPLETED");
        verify(opdVisits).updateStatus(visitId,"COMPLETED");
        verify(consultationService).complete(consultationId);
        verify(appointments).completeFromDoctorWorkflow(appointmentId);
        verify(appointments, never()).updateStatus(appointmentId,"COMPLETED");
    }

    @Test
    void completeAppliesInvestigationsFromTheCompletionRequestBeforeCompleting() {
        OpdVisit visit = visit("IN_CONSULTATION");
        Consultation encounter = new Consultation();
        encounter.setId(consultationId);
        encounter.setOpdVisitId(visitId);
        encounter.setStatus("DRAFT");
        encounter.setCreatedAt(Instant.now());
        when(appointments.get(appointmentId))
                .thenReturn(appointment("IN_CONSULTATION"),appointment("COMPLETED"));
        when(visits.findByAppointmentId(appointmentId)).thenReturn(Optional.of(visit));
        when(consultations.findByOpdVisitId(visitId)).thenReturn(List.of(encounter));
        when(consultationService.complete(consultationId)).thenReturn(consultation("COMPLETED"));
        when(appointments.completeFromDoctorWorkflow(appointmentId)).thenReturn(appointment("COMPLETED"));
        var investigation = new InvestigationItemRequest(
                "Outside MRI", "RADIOLOGY", "EXTERNAL", null, "Bring prior images", true);
        var request = new ConsultationRequest(
                doctorUserId, "Knee pain", null, null, null, null, "DRAFT", List.of(investigation));

        service.complete(appointmentId, request);

        ArgumentCaptor<ConsultationRequest> savedRequest = ArgumentCaptor.forClass(ConsultationRequest.class);
        verify(consultationService).update(eq(consultationId), savedRequest.capture());
        assertThat(savedRequest.getValue().investigations()).containsExactly(investigation);
        verify(consultationService).complete(consultationId);
    }

    @Test
    void completeRejectsWeekendFollowUpBeforeSavingAnyClinicalChanges() {
        OpdVisit visit = visit("IN_CONSULTATION");
        Consultation encounter = new Consultation();
        encounter.setId(consultationId);
        encounter.setOpdVisitId(visitId);
        encounter.setStatus("DRAFT");
        when(appointments.get(appointmentId)).thenReturn(appointment("IN_CONSULTATION"));
        when(visits.findByAppointmentId(appointmentId)).thenReturn(Optional.of(visit));
        when(consultations.findByOpdVisitId(visitId)).thenReturn(List.of(encounter));
        var request = new ConsultationRequest(doctorUserId, "Pain", null, null, null, null,
                "DRAFT", List.of(), List.of(), "Advice",
                new ConsultationFollowUpRequest(true, LocalDate.of(2026, 12, 26), LocalTime.of(9, 0)));

        assertThatThrownBy(() -> service.complete(appointmentId, request))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                .hasMessageContaining("weekdays");

        verify(consultationService, never()).update(any(), any());
        verify(consultationService, never()).complete(any());
    }

    @Test
    void completeCommitsMedicinesAndCreatesOrdersForInHouseInvestigations() {
        OpdVisit visit = visit("IN_CONSULTATION");
        Consultation encounter = new Consultation();
        encounter.setId(consultationId);
        encounter.setOpdVisitId(visitId);
        encounter.setStatus("DRAFT");
        when(appointments.get(appointmentId)).thenReturn(appointment("IN_CONSULTATION"));
        when(visits.findByAppointmentId(appointmentId)).thenReturn(Optional.of(visit));
        when(consultations.findByOpdVisitId(visitId)).thenReturn(List.of(encounter));
        when(consultationService.update(eq(consultationId), any()))
                .thenReturn(consultation("DRAFT"));
        Instant completedAt = Instant.parse("2026-04-26T05:00:00Z");
        var finalInvestigation = new com.hms.modules.clinical.dto.response.InvestigationItemResponse(
                UUID.randomUUID(), "CBC", "LAB", "EXTERNAL", null, null, false, "NONE", completedAt);
        var finalConsultation = new ConsultationResponse(
                consultationId, visitId, doctorUserId, "Pain", null, null, "Assessment", "Advice",
                "COMPLETED", completedAt, null, completedAt, completedAt, List.of(finalInvestigation),
                List.of(), "Advice",
                new com.hms.modules.clinical.dto.response.ConsultationFollowUpResponse(
                        true, LocalDate.of(2026, 12, 28), LocalTime.of(9, 0)));
        when(consultationService.complete(consultationId)).thenReturn(finalConsultation);
        when(appointments.completeFromDoctorWorkflow(appointmentId)).thenReturn(appointment("COMPLETED"));
        var medicine = new ConsultationMedicineRequest(
                "Medicine", "1 tablet", "1-0-0", 5, "Days", "After food", "With water",
                new java.math.BigDecimal("5"));
        var lab = new InvestigationItemRequest(
                "CBC", "LAB", "IN_HOUSE", UUID.randomUUID(), null, false);
        var radiology = new InvestigationItemRequest(
                "X-ray", "RADIOLOGY", "IN_HOUSE", UUID.randomUUID(), null, false);
        var external = new InvestigationItemRequest(
                "External panel", "LAB", "EXTERNAL", null, null, false);
        var request = new ConsultationRequest(doctorUserId, "Pain", null, null, "Assessment",
                "Advice", "DRAFT", List.of(lab, radiology, external), List.of(medicine), "Advice",
                new ConsultationFollowUpRequest(true, LocalDate.of(2026, 12, 28), LocalTime.of(9, 0)));
        when(prescriptions.saveConsultationMedicines(visitId, List.of(medicine), true))
                .thenReturn(List.of(new ConsultationMedicineResponse(
                        "Medicine", "1 tablet", "1-0-0", 5, "Days", "After food", "With water",
                        new java.math.BigDecimal("5"))));

        var result = service.complete(appointmentId, request);

        assertThat(result.consultation().status()).isEqualTo("COMPLETED");
        assertThat(result.consultation().medicines()).hasSize(1);
        assertThat(result.prescriptionSnapshot()).isNotNull();
        assertThat(result.prescriptionSnapshot().appointmentId()).isEqualTo(appointmentId);
        assertThat(result.prescriptionSnapshot().visitId()).isEqualTo(visitId);
        assertThat(result.prescriptionSnapshot().patientId()).isEqualTo(patientId);
        assertThat(result.prescriptionSnapshot().branchId()).isEqualTo(branchId);
        assertThat(result.prescriptionSnapshot().medicines().getFirst().qty())
                .isEqualByComparingTo("5");
        assertThat(result.prescriptionSnapshot().investigations()).containsExactly(finalInvestigation);
        assertThat(result.prescriptionSnapshot().advice()).isEqualTo("Advice");
        assertThat(result.prescriptionSnapshot().followUp().required()).isTrue();
        assertThat(result.prescriptionSnapshot().visitDate()).isEqualTo(completedAt);
        ArgumentCaptor<ConsultationRequest> clinicalSnapshot = ArgumentCaptor.forClass(ConsultationRequest.class);
        verify(consultationService).update(eq(consultationId), clinicalSnapshot.capture());
        assertThat(clinicalSnapshot.getValue().advice()).isEqualTo("Advice");
        assertThat(clinicalSnapshot.getValue().followUp()).isEqualTo(
                new ConsultationFollowUpRequest(true, LocalDate.of(2026, 12, 28), LocalTime.of(9, 0)));
        verify(prescriptions).saveConsultationMedicines(visitId, List.of(medicine), true);
        verify(labOrders).create(argThat(order -> order.items().size() == 1
                && order.items().getFirst().labTestMasterId().equals(lab.catalogItemId())));
        verify(radiologyOrders).create(argThat(order ->
                order.procedureId().equals(radiology.catalogItemId())));
        verify(opdVisits).updateStatus(visitId, "COMPLETED");
        verify(appointments).completeFromDoctorWorkflow(appointmentId);
    }

    @Test
    void crossTenantBranchOrDoctorAppointmentsAreNotRevealedOrStarted() {
        when(jdbc.queryForList(anyString(),any(Object[].class))).thenReturn(List.of());

        assertThatThrownBy(() -> service.start(appointmentId))
                .isInstanceOf(ResourceNotFoundException.class);

        ArgumentCaptor<String> query = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> parameters = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).queryForList(query.capture(), parameters.capture());
        assertThat(query.getValue()).contains(
                "a.organization_id=?", "a.branch_id=?", "d.user_id=?");
        assertThat(parameters.getValue())
                .contains(appointmentId, organizationId, branchId, doctorUserId);
        verifyNoInteractions(visits,consultations,consultationService,opdVisits);
        verify(appointments,never()).get(any());
    }

    private OpdVisit visit(String status) {
        OpdVisit visit=new OpdVisit();
        visit.setId(visitId);
        visit.setAppointmentId(appointmentId);
        visit.setOrganizationId(organizationId);
        visit.setBranchId(branchId);
        visit.setPatientId(patientId);
        visit.setDoctorId(doctorUserId);
        visit.setStatus(status);
        return visit;
    }

    private AppointmentResponse appointment(String status) {
        return new AppointmentResponse(appointmentId,organizationId,branchId,patientId,UUID.randomUUID(),
                UUID.randomUUID(),UUID.randomUUID(),"APT-1",Instant.now(),Instant.now().plusSeconds(1800),
                status,null,doctorUserId,Instant.now(),Instant.now(),"Patient","MRN-1","+91 98765 43210",34,"F",
                "Doctor","Medicine","Consultation",null,null,null,null,null,null,null,status,
                UUID.randomUUID(),"NEW",
                new java.math.BigDecimal("500"),"INR",7,null,true,Instant.now(),"Hospital Visit",
                null,null,null,null,null,null,null,null,false);
    }

    private ConsultationResponse consultation(String status) {
        return new ConsultationResponse(consultationId,visitId,doctorUserId,"Pain",null,null,null,null,status,
                status.equals("COMPLETED")?Instant.now():null,null,Instant.now(),Instant.now(),List.of());
    }
}
