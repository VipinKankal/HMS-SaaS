package com.hms.modules.appointment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementSetter;
import org.springframework.jdbc.core.ResultSetExtractor;

import com.hms.modules.appointment.entity.Appointment;
import com.hms.modules.appointment.repository.AppointmentRepository;
import com.hms.security.AuthorizationService;

class AppointmentAutoCheckInTest {
    private final AppointmentRepository repository = mock(AppointmentRepository.class);
    private final AuthorizationService authorization = mock(AuthorizationService.class);
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final com.hms.modules.audit.service.AuditService audit =
            mock(com.hms.modules.audit.service.AuditService.class);
    private final UUID organizationId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();
    private final UUID appointmentId = UUID.randomUUID();
    private AppointmentService service;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        var constructor = Arrays.stream(AppointmentService.class.getDeclaredConstructors())
                .max(Comparator.comparingInt((java.lang.reflect.Constructor<?> item) ->
                        item.getParameterCount()))
                .orElseThrow();
        Object[] dependencies = Arrays.stream(constructor.getParameterTypes()).map(type -> {
            if (type == AppointmentRepository.class) return repository;
            if (type == AuthorizationService.class) return authorization;
            if (type == JdbcTemplate.class) return jdbc;
            if (type == com.hms.modules.audit.service.AuditService.class) return audit;
            return mock(type);
        }).toArray();
        constructor.setAccessible(true);
        service = (AppointmentService) constructor.newInstance(dependencies);
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(authorization.requireBranchId()).thenReturn(branchId);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(1);
        when(jdbc.query(anyString(), any(PreparedStatementSetter.class),
                org.mockito.ArgumentMatchers.<ResultSetExtractor<Map<UUID, Map<String, Object>>>>any()))
                .thenReturn(Map.of());
    }

    @Test
    void doctorConsultationAutoCheckInIsAuditedOnceAndKeepsItsOriginalTimestamp() {
        Appointment appointment = new Appointment();
        appointment.setId(appointmentId);
        appointment.setOrganizationId(organizationId);
        appointment.setBranchId(branchId);
        appointment.setPatientId(UUID.randomUUID());
        appointment.setDoctorId(UUID.randomUUID());
        appointment.setStatus("BOOKED");
        when(repository.findForUpdate(appointmentId)).thenReturn(Optional.of(appointment));
        when(repository.save(appointment)).thenReturn(appointment);

        var first = service.autoCheckInFromDoctorWorkflow(appointmentId);
        var checkedInAt = first.checkedInAt();
        var second = service.autoCheckInFromDoctorWorkflow(appointmentId);

        assertThat(first.status()).isEqualTo("CHECKED_IN");
        assertThat(first.autoCheckedIn()).isTrue();
        assertThat(checkedInAt).isNotNull();
        assertThat(second.checkedInAt()).isEqualTo(checkedInAt);
        assertThat(second.autoCheckedIn()).isTrue();
        verify(authorization, org.mockito.Mockito.times(2)).requireRole("DOCTOR");
        verify(authorization, org.mockito.Mockito.times(2)).requirePermission("CONSULTATION_CREATE");
        verify(audit).record(org.mockito.ArgumentMatchers.argThat(entry ->
                entry.action().equals("AUTO_CHECK_IN_ON_CONSULT_START")
                        && entry.entityId().equals(appointmentId)
                        && "BOOKED".equals(entry.oldValues())
                        && "CHECKED_IN".equals(entry.newValues())));
        verify(repository).save(appointment);
        verifyNoMoreInteractions(audit);
    }
}
