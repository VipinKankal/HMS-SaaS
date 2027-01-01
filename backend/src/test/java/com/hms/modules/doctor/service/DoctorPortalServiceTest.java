package com.hms.modules.doctor.service;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.time.OffsetDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.response.PageResponse;
import com.hms.modules.appointment.dto.response.AppointmentResponse;
import com.hms.modules.appointment.service.AppointmentService;
import com.hms.modules.audit.service.AuditService;
import com.hms.security.AuthorizationService;

@ExtendWith(MockitoExtension.class)
class DoctorPortalServiceTest {

    @Mock
    private JdbcTemplate jdbc;
    @Mock
    private AuthorizationService authorization;
    @Mock
    private AppointmentService appointments;
    @Mock
    private AuditService audit;

    private DoctorPortalService service;

    @BeforeEach
    void setUp() {
        service = new DoctorPortalService(jdbc, authorization, appointments, audit);
    }

    @Test
    void appointmentPageSizeIsCappedAtSeven() {
        PageResponse<AppointmentResponse> expected = PageResponse.of(List.of(), 4, 7, 0, 0);
        when(appointments.list(
                eq(null), eq(null), eq("WAITING"), eq(null), eq(null), eq(null),
                eq(4), eq(7), eq("patient"), eq("FOLLOW_UP")))
                .thenReturn(expected);

        PageResponse<AppointmentResponse> result = service.listAppointments(
                4, 100, "WAITING", "FOLLOW_UP", "patient");

        assertSame(expected, result);
        verify(authorization).requireRole("DOCTOR");
        verify(authorization).requirePermission("APPOINTMENT_VIEW");
        verify(appointments).list(
                null, null, "WAITING", null, null, null, 4, 7, "patient", "FOLLOW_UP");
    }

    @Test
    void appointmentSearchAndFiltersAreForwardedToTheTenantScopedServerPage() {
        when(appointments.list(
                eq(null), eq(null), eq("COMPLETED"), eq(null), eq(null), eq(null),
                eq(0), eq(7), eq("headache"), eq("CONSULTATION")))
                .thenReturn(PageResponse.of(List.of(), 0, 7, 0, 0));

        service.listAppointments(0, 7, "COMPLETED", "CONSULTATION", "headache");

        verify(authorization).requireRole("DOCTOR");
        verify(appointments).list(
                null, null, "COMPLETED", null, null, null, 0, 7, "headache", "CONSULTATION");
    }

    @Test
    void patientListUsesTheSharedScopedDoctorProfileResolver() {
        UUID doctorId = java.util.UUID.randomUUID();
        UUID organizationId = java.util.UUID.randomUUID();
        UUID branchId = java.util.UUID.randomUUID();
        when(appointments.resolveCurrentDoctorProfileId()).thenReturn(doctorId);
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(authorization.requireBranchId()).thenReturn(branchId);
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(0L);
        when(jdbc.query(anyString(), org.mockito.ArgumentMatchers.<RowMapper<Object>>any(),
                any(Object[].class))).thenReturn(List.of());

        assertThat(service.listPatients(0, 7, null).content()).isEmpty();

        verify(appointments).resolveCurrentDoctorProfileId();
        verify(jdbc).queryForObject(anyString(), eq(Long.class), eq(organizationId),
                eq(branchId), eq(doctorId), eq("ALL"), eq("ALL"), eq("ALL"), isNull(), isNull());
    }

    @Test
    void patientListAppliesTheSelectedServerFilterBeforePagination() {
        UUID doctorId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(appointments.resolveCurrentDoctorProfileId()).thenReturn(doctorId);
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(authorization.requireBranchId()).thenReturn(branchId);
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(2L);
        when(jdbc.query(anyString(), org.mockito.ArgumentMatchers.<RowMapper<Object>>any(),
                any(Object[].class))).thenReturn(List.of());

        var result = service.listPatients(0, 7, null, "FOLLOW_UP_DUE");

        assertThat(result.totalElements()).isEqualTo(2);
        org.mockito.ArgumentCaptor<Object[]> args = org.mockito.ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).queryForObject(anyString(), eq(Long.class), args.capture());
        assertThat(args.getValue()).contains(organizationId, branchId, doctorId,
                "FOLLOW_UP_DUE", null);
    }

    @Test
    void dashboardSummaryUsesBranchLocalCompletionDayAndUnpagedCounts() {
        UUID doctorId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(appointments.resolveCurrentDoctorProfileId()).thenReturn(doctorId);
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(authorization.requireBranchId()).thenReturn(branchId);
        when(authorization.currentUserId()).thenReturn(userId);
        when(jdbc.queryForObject(anyString(), eq(String.class), eq(branchId))).thenReturn("Asia/Kolkata");
        when(jdbc.queryForMap(anyString(), eq(organizationId), eq(branchId), eq(doctorId)))
                .thenReturn(Map.of("assigned_patients", 12L, "appointments", 140L, "pending_consults", 4L));
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(3L);

        var result = service.dashboardSummary();

        assertThat(result.assignedPatients()).isEqualTo(12);
        assertThat(result.appointments()).isEqualTo(140);
        assertThat(result.pendingConsults()).isEqualTo(4);
        assertThat(result.completedToday()).isEqualTo(3);
        assertThat(result.timeZone()).isEqualTo("Asia/Kolkata");
        org.mockito.ArgumentCaptor<Object[]> bounds = org.mockito.ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).queryForObject(anyString(), eq(Long.class), bounds.capture());
        assertThat(bounds.getValue()).hasSize(5);
        assertThat(bounds.getValue()[0]).isEqualTo(organizationId);
        assertThat(bounds.getValue()[1]).isEqualTo(branchId);
        assertThat(bounds.getValue()[2]).isEqualTo(userId);
        assertThat(bounds.getValue()[3]).isInstanceOf(OffsetDateTime.class);
        assertThat(bounds.getValue()[4]).isInstanceOf(OffsetDateTime.class);
    }

    @Test
    void diagnosticsRequireTheDedicatedDoctorPermissionBeforeReadingData() {
        doThrow(new AuthorizationException("ACCESS_DENIED", "Missing permission"))
                .when(authorization).requirePermission("DOCTOR_CLINICAL_RECORD_VIEW");

        assertThrows(AuthorizationException.class,
                () -> service.listDiagnostics(0, 7, null, null));

        verify(authorization).requireRole("DOCTOR");
        verifyNoInteractions(jdbc);
    }

    @Test
    void diagnosticsRedactResultsAndReportMissingLabResultPermission() {
        when(authorization.hasPermission("LAB_RESULT_VIEW")).thenReturn(false);
        when(authorization.requireOrganizationId()).thenReturn(UUID.randomUUID());
        when(authorization.requireBranchId()).thenReturn(UUID.randomUUID());
        when(authorization.currentUserId()).thenReturn(UUID.randomUUID());
        when(appointments.resolveCurrentDoctorProfileId()).thenReturn(UUID.randomUUID());
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(0L);
        when(jdbc.query(anyString(), org.mockito.ArgumentMatchers.<RowMapper<Object>>any(),
                any(Object[].class))).thenReturn(List.of());

        var response = service.listDiagnosticsPage(0, 7, null, null, "MY_PATIENTS");

        assertThat(response.resultPermissionGranted()).isFalse();
        assertThat(response.page().content()).isEmpty();
        org.mockito.ArgumentCaptor<String> sql = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.ArgumentCaptor<Object[]> parameters =
                org.mockito.ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).queryForObject(sql.capture(), eq(Long.class), parameters.capture());
        assertThat(sql.getValue()).contains("CASE WHEN ?");
        assertThat(parameters.getValue()[1]).isEqualTo(false);
        assertThat(parameters.getValue()[6]).isEqualTo(false);
        verify(authorization).hasPermission("LAB_RESULT_VIEW");
        verify(authorization, never()).requirePermission("LAB_RESULT_VIEW");
    }
}
