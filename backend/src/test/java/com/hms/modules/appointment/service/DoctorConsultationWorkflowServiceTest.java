package com.hms.modules.appointment.service;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.exception.AuthorizationException;
import com.hms.modules.appointment.dto.response.AppointmentResponse;
import com.hms.modules.clinical.dto.request.ConsultationRequest;
import com.hms.modules.clinical.dto.request.InvestigationItemRequest;
import com.hms.modules.clinical.dto.response.ConsultationResponse;
import com.hms.modules.clinical.entity.Consultation;
import com.hms.modules.clinical.repository.ConsultationRepository;
import com.hms.modules.clinical.service.ConsultationService;
import com.hms.modules.opd.entity.OpdVisit;
import com.hms.modules.opd.repository.OpdVisitRepository;
import com.hms.modules.opd.service.OpdVisitService;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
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
    private final DoctorConsultationWorkflowService service = new DoctorConsultationWorkflowService(
            authorization,jdbc,appointments,visits,opdVisits,consultations,consultationService);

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
    void anotherDoctorsAppointmentIsNotRevealedOrStarted() {
        when(jdbc.queryForList(anyString(),any(Object[].class))).thenReturn(List.of());

        assertThatThrownBy(() -> service.start(appointmentId))
                .isInstanceOf(ResourceNotFoundException.class);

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
                status,null,doctorUserId,Instant.now(),Instant.now(),"Patient","MRN-1",34,"F",
                "Doctor","Medicine","Consultation",null,null,null,null,null,null,null,status,
                UUID.randomUUID(),"NEW",
                new java.math.BigDecimal("500"),"INR",7,null,true,Instant.now(),"Hospital Visit",
                null,null,null,null,null,null,null);
    }

    private ConsultationResponse consultation(String status) {
        return new ConsultationResponse(consultationId,visitId,doctorUserId,"Pain",null,null,null,null,status,
                status.equals("COMPLETED")?Instant.now():null,null,Instant.now(),Instant.now(),List.of());
    }
}
