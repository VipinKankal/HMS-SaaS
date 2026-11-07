package com.hms.modules.appointment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementSetter;
import org.springframework.jdbc.core.ResultSetExtractor;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.hms.modules.appointment.entity.Appointment;
import com.hms.modules.appointment.repository.AppointmentRepository;
import com.hms.modules.appointment.service.AppointmentService;
import com.hms.common.exception.InvalidStateTransitionException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
class AppointmentSecurityTest {
    final AppointmentRepository repository = mock(AppointmentRepository.class);
    final AuthorizationService auth = mock(AuthorizationService.class);
    final com.hms.modules.opd.service.OpdVisitService opdVisits = mock(com.hms.modules.opd.service.OpdVisitService.class);
    final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    final AppointmentService service = new AppointmentService(repository, auth, mock(com.hms.modules.opd.service.NumberingService.class),
            mock(com.hms.modules.doctor.service.DoctorAvailabilityService.class), jdbc,
            mock(com.hms.modules.audit.service.AuditService.class), mock(com.hms.modules.doctor.repository.DoctorFeeRepository.class), opdVisits);
    final UUID organization = UUID.randomUUID(), branch = UUID.randomUUID(), id = UUID.randomUUID();
    @BeforeEach void displayLookup() {
        when(jdbc.query(anyString(), any(PreparedStatementSetter.class),
                org.mockito.ArgumentMatchers.<ResultSetExtractor<Map<UUID, Map<String, Object>>>>any()))
                .thenReturn(Map.of());
    }
    Appointment appointment(String status) {
        Appointment a = new Appointment(); a.setId(id); a.setOrganizationId(organization); a.setBranchId(branch); a.setStatus(status);
        when(auth.requireOrganizationId()).thenReturn(organization); when(auth.requireBranchId()).thenReturn(branch);
        return a;
    }
    @Test void foreignOrganizationCannotReadAnAppointment() {
        Appointment a = appointment("BOOKED"); a.setOrganizationId(UUID.randomUUID());
        when(repository.findById(id)).thenReturn(Optional.of(a));
        assertThatThrownBy(() -> service.get(id)).isInstanceOf(ResourceNotFoundException.class);
        verify(auth).requirePermission("APPOINTMENT_VIEW");
    }
    @Test void foreignBranchCannotMutateAnAppointment() {
        Appointment a = appointment("BOOKED"); a.setBranchId(UUID.randomUUID());
        when(repository.findForUpdate(id)).thenReturn(Optional.of(a));
        assertThatThrownBy(() -> service.updateStatus(id, "CANCELLED")).isInstanceOf(ResourceNotFoundException.class);
        verify(repository, never()).save(any());
    }
    @Test void waitingMustEnterConsultationBeforeCompletion() {
        Appointment a = appointment("WAITING"); when(repository.findForUpdate(id)).thenReturn(Optional.of(a));
        assertThatThrownBy(() -> service.updateStatus(id, "COMPLETED")).isInstanceOf(InvalidStateTransitionException.class);
        verify(repository, never()).save(any());
    }
    @Test void bookedCanBeConfirmedAndCancellationNeedsDedicatedPermission() {
        Appointment a = appointment("BOOKED"); when(repository.findForUpdate(id)).thenReturn(Optional.of(a));
        when(repository.save(a)).thenReturn(a);
        assertThat(service.updateStatus(id, "CONFIRMED").status()).isEqualTo("CONFIRMED");
        assertThat(service.updateStatus(id, "CANCELLED").status()).isEqualTo("CANCELLED");
        verify(auth).requirePermission("APPOINTMENT_CANCEL");
    }
    @Test void checkInUsesTheCanonicalOpdVisitPathAndDedicatedPermission() {
        Appointment a = appointment("CONFIRMED");
        a.setPatientId(UUID.randomUUID()); a.setDoctorId(UUID.randomUUID()); a.setDepartmentId(UUID.randomUUID());
        when(repository.findForUpdate(id)).thenReturn(Optional.of(a)); when(repository.save(a)).thenReturn(a);
        service.checkIn(id);
        verify(auth).requirePermission("APPOINTMENT_CHECK_IN");
        verify(opdVisits).createCheckedInAppointmentVisit(any());
        assertThat(a.getStatus()).isEqualTo("CHECKED_IN");
    }
}
