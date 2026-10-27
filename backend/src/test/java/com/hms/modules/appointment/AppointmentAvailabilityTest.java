package com.hms.modules.appointment;

import com.hms.modules.appointment.repository.AppointmentRepository;
import com.hms.modules.appointment.service.AppointmentService;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AppointmentAvailabilityTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final AuthorizationService authorization = mock(AuthorizationService.class);
    private final AppointmentService service = new AppointmentService(
            mock(AppointmentRepository.class), authorization, mock(com.hms.modules.opd.service.NumberingService.class),
            mock(com.hms.modules.doctor.service.DoctorAvailabilityService.class), jdbc,
            mock(com.hms.modules.audit.service.AuditService.class), mock(com.hms.modules.doctor.repository.DoctorFeeRepository.class),
            mock(com.hms.modules.opd.service.OpdVisitService.class));

    @Test
    void doesNotOfferSlotsOnAnActiveBranchHoliday() {
        UUID organization = UUID.randomUUID();
        UUID branch = UUID.randomUUID();
        UUID doctor = UUID.randomUUID();
        UUID department = UUID.randomUUID();
        LocalDate date = LocalDate.now().plusDays(2);
        when(authorization.requireOrganizationId()).thenReturn(organization);
        when(authorization.requireBranchId()).thenReturn(branch);
        when(jdbc.queryForObject(startsWith("select timezone from branches"), eq(String.class), eq(branch))).thenReturn("UTC");
        when(jdbc.queryForObject(contains("doctor_profiles"), eq(Integer.class), eq(doctor), eq(organization))).thenReturn(1);
        when(jdbc.queryForObject(contains("from departments"), eq(Integer.class), eq(department), eq(organization))).thenReturn(1);
        when(jdbc.queryForObject(contains("from holidays"), eq(Integer.class), eq(organization), eq(branch), any())).thenReturn(1);

        assertThat(service.availableSlots(doctor, department, date, 30)).isEmpty();
        verify(authorization).requirePermission("APPOINTMENT_CREATE");
    }
}
