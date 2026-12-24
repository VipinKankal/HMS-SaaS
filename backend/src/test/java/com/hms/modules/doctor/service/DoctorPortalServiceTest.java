package com.hms.modules.doctor.service;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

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
    void diagnosticsRequireTheDedicatedDoctorPermissionBeforeReadingData() {
        doThrow(new AuthorizationException("ACCESS_DENIED", "Missing permission"))
                .when(authorization).requirePermission("DOCTOR_CLINICAL_RECORD_VIEW");

        assertThrows(AuthorizationException.class,
                () -> service.listDiagnostics(0, 7, null, null));

        verify(authorization).requireRole("DOCTOR");
        verifyNoInteractions(jdbc);
    }
}
