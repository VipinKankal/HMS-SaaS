package com.hms.modules.opd;

import com.hms.modules.opd.policy.OpdVisitStatusTransitionPolicy;

import org.springframework.data.domain.Page;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.response.PageResponse;
import com.hms.modules.opd.dto.request.OpdVisitRequest;
import com.hms.modules.opd.dto.response.OpdVisitResponse;
import com.hms.modules.opd.entity.OpdVisit;
import com.hms.modules.opd.repository.OpdVisitRepository;
import org.springframework.data.jpa.domain.Specification;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.opd.service.OpdVisitService;
@ExtendWith(MockitoExtension.class)
class OpdVisitServiceTest {

    @Mock
    private OpdVisitRepository repository;
    @Mock
    private NumberingService numberingService;
    @Mock
    private OpdVisitStatusTransitionPolicy statusTransitionPolicy;
    @Mock private com.hms.security.AuthorizationService authorization;
    @Mock private com.hms.modules.audit.service.AuditService audit;
    @Mock private org.springframework.jdbc.core.JdbcTemplate jdbc;
    private final UUID organization = UUID.randomUUID(), branch = UUID.randomUUID();

    @org.junit.jupiter.api.BeforeEach void identity() {
        org.mockito.Mockito.lenient().when(authorization.requireOrganizationId()).thenReturn(organization);
        org.mockito.Mockito.lenient().when(authorization.requireBranchId()).thenReturn(branch);
    }

    @InjectMocks
    private OpdVisitService service;

    @Test
    void create_generatesVisitNumberAndSetsDefaults() {
        UUID orgId = organization;
        UUID branchId = branch;
        OpdVisitRequest request = new OpdVisitRequest(orgId, branchId, UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID(), null, UUID.randomUUID(), null, null);
        when(numberingService.next(eq("OPD_VISIT"), eq(orgId), eq(branchId), eq("OPD")))
                .thenReturn("OPD000001");
        when(repository.save(any(OpdVisit.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jdbc.queryForObject(any(String.class), eq(Integer.class), eq(request.patientId()), eq(orgId))).thenReturn(1);
        when(jdbc.queryForObject(any(String.class), eq(Integer.class), eq(request.doctorId()), eq(orgId))).thenReturn(1);
        when(jdbc.queryForObject(any(String.class), eq(Integer.class), eq(request.departmentId()), eq(orgId))).thenReturn(1);
        when(jdbc.queryForObject(any(String.class), eq(Integer.class), eq(request.visitTypeId()), eq(orgId))).thenReturn(1);

        OpdVisitResponse response = service.create(request);
        assertEquals("OPD000001", response.visitNumber());
        assertEquals("WAITING", response.status());
    }

    @Test
    void appointmentCheckInReturnsTheExistingVisitInsteadOfIssuingAnotherToken() {
        UUID patient = UUID.randomUUID(), appointment = UUID.randomUUID();
        OpdVisit existing = new OpdVisit(); existing.setId(UUID.randomUUID()); existing.setOrganizationId(organization);
        existing.setBranchId(branch); existing.setPatientId(patient); existing.setVisitNumber("OPD000001"); existing.setStatus("REGISTERED");
        var request = new OpdVisitRequest(organization, branch, patient, null, null, appointment, null, "REGISTERED", null);
        when(jdbc.queryForObject(any(String.class), eq(Integer.class), eq(patient), eq(organization))).thenReturn(1);
        when(jdbc.queryForObject(org.mockito.ArgumentMatchers.contains("from appointments"), eq(Integer.class), eq(appointment), eq(organization), eq(branch), eq(patient))).thenReturn(1);
        when(repository.findByAppointmentId(appointment)).thenReturn(Optional.of(existing));

        OpdVisitResponse response = service.createCheckedInAppointmentVisit(request);

        assertEquals("OPD000001", response.visitNumber());
        org.mockito.Mockito.verify(repository, org.mockito.Mockito.never()).save(any());
    }

    @Test
    void get_notFound_throws() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.get(id));
    }

    @Test
    void updateStatus_transitionsWithTimestamps() {
        UUID id = UUID.randomUUID();
        OpdVisit visit = new OpdVisit();
        visit.setId(id);
        visit.setOrganizationId(organization); visit.setBranchId(branch);
        visit.setStatus("WAITING");
        when(repository.findForUpdate(id)).thenReturn(Optional.of(visit));
        when(repository.save(any(OpdVisit.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OpdVisitResponse response = service.updateStatus(id, "IN_CONSULTATION");
        assertEquals("IN_CONSULTATION", response.status());
        assertNotNull(response.consultationStartedAt());
        verify(statusTransitionPolicy).validate("WAITING", "IN_CONSULTATION");
    }

    @Test
    void updateStatus_completeSetsCompletedAt() {
        UUID id = UUID.randomUUID();
        OpdVisit visit = new OpdVisit();
        visit.setId(id);
        visit.setOrganizationId(organization); visit.setBranchId(branch);
        visit.setStatus("IN_CONSULTATION");
        when(repository.findForUpdate(id)).thenReturn(Optional.of(visit));
        when(repository.save(any(OpdVisit.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OpdVisitResponse response = service.updateStatus(id, "COMPLETED");
        assertEquals("COMPLETED", response.status());
        assertNotNull(response.completedAt());
    }

    @Test
    void list_filtersByPatientAndStatus() {
        UUID patientId = UUID.randomUUID();
        Page<OpdVisit> page = new org.springframework.data.domain.PageImpl<>(java.util.List.of(new OpdVisit()));
        when(repository.findAll(org.mockito.ArgumentMatchers.<Specification<OpdVisit>>any(),
                any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(page);
        PageResponse<OpdVisitResponse> response = service.list(patientId, null, "REGISTERED", null, null, null, 0, 20);
        assertEquals(1, response.content().size());
        verify(repository).findAll(org.mockito.ArgumentMatchers.<Specification<OpdVisit>>any(),
                any(org.springframework.data.domain.Pageable.class));
    }

    @Test void foreignBranchVisitIsHidden() {
        UUID id = UUID.randomUUID(); OpdVisit visit = new OpdVisit();
        visit.setOrganizationId(organization); visit.setBranchId(UUID.randomUUID());
        when(repository.findById(id)).thenReturn(Optional.of(visit));
        assertThrows(ResourceNotFoundException.class, () -> service.get(id));
    }

    @Test void doctorCannotReadAnotherDoctorsBranchVisit() {
        UUID id = UUID.randomUUID();
        UUID currentUser = UUID.randomUUID();
        OpdVisit visit = new OpdVisit();
        visit.setOrganizationId(organization);
        visit.setBranchId(branch);
        visit.setDoctorId(UUID.randomUUID());
        when(repository.findById(id)).thenReturn(Optional.of(visit));
        when(authorization.hasRole("DOCTOR")).thenReturn(true);
        when(authorization.currentUserId()).thenReturn(currentUser);

        assertThrows(ResourceNotFoundException.class, () -> service.get(id));
    }

    @Test void foreignDoctorIsRejectedBeforeVisitOrAppointmentMutation() {
        UUID patient = UUID.randomUUID(), doctor = UUID.randomUUID();
        var request = new OpdVisitRequest(organization, branch, patient, doctor, null, null, null, null, null);
        when(jdbc.queryForObject(any(String.class), eq(Integer.class), eq(patient), eq(organization))).thenReturn(1);
        when(jdbc.queryForObject(any(String.class), eq(Integer.class), eq(doctor), eq(organization))).thenReturn(0);
        assertThrows(ResourceNotFoundException.class, () -> service.create(request));
        org.mockito.Mockito.verifyNoInteractions(repository, numberingService, audit);
    }
}
