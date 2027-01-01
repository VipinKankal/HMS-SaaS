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
import com.hms.modules.appointment.service.FollowUpEligibilityService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.pricing.service.DoctorConsultationPricing;
import java.math.BigDecimal;
class AppointmentSecurityTest {
    final AppointmentRepository repository = mock(AppointmentRepository.class);
    final AuthorizationService auth = mock(AuthorizationService.class);
    final com.hms.modules.opd.service.OpdVisitService opdVisits = mock(com.hms.modules.opd.service.OpdVisitService.class);
    final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    final DoctorConsultationPricing consultationPricing = mock(DoctorConsultationPricing.class);
    final FollowUpEligibilityService followUpEligibility = mock(FollowUpEligibilityService.class);
    final com.hms.modules.appointment.service.AppointmentBillingService appointmentBilling =
            mock(com.hms.modules.appointment.service.AppointmentBillingService.class);
    AppointmentService service;
    final UUID organization = UUID.randomUUID(), branch = UUID.randomUUID(), id = UUID.randomUUID();
    @BeforeEach void displayLookup() {
        try {
            var constructor = Arrays.stream(AppointmentService.class.getDeclaredConstructors())
                    .max(Comparator.comparingInt((java.lang.reflect.Constructor<?> c) -> c.getParameterCount()))
                    .orElseThrow();
            Object[] dependencies = Arrays.stream(constructor.getParameterTypes()).map(type -> {
                if (type == AppointmentRepository.class) return repository;
                if (type == AuthorizationService.class) return auth;
                if (type == com.hms.modules.opd.service.OpdVisitService.class) return opdVisits;
                if (type == JdbcTemplate.class) return jdbc;
                if (type == DoctorConsultationPricing.class) return consultationPricing;
                if (type == FollowUpEligibilityService.class) return followUpEligibility;
                if (type == com.hms.modules.appointment.service.AppointmentBillingService.class) return appointmentBilling;
                return mock(type);
            }).toArray();
            constructor.setAccessible(true);
            service = (AppointmentService) constructor.newInstance(dependencies);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unable to construct AppointmentService for test", e);
        }
        when(jdbc.query(anyString(), any(PreparedStatementSetter.class),
                org.mockito.ArgumentMatchers.<ResultSetExtractor<Map<UUID, Map<String, Object>>>>any()))
                .thenReturn(Map.of());
        when(consultationPricing.resolve(any(), any(), any(), any()))
                .thenReturn(new DoctorConsultationPricing.Effective(
                        UUID.randomUUID(), BigDecimal.ONE, BigDecimal.ONE, branch, java.time.Instant.now(), 1));
        when(followUpEligibility.evaluate(any(), any(), any()))
                .thenReturn(new FollowUpEligibilityService.Eligibility(true, null, null, null, null, null));
        Map<String, Object> feeRow = new java.util.HashMap<>();
        feeRow.put("consultation_fee_snapshot", BigDecimal.ONE);
        feeRow.put("consultation_fee_type", "FRESH");
        feeRow.put("follow_up_original_consultation_id", null);
        when(jdbc.queryForList(anyString(), any(Object[].class)))
                .thenReturn(java.util.List.of(feeRow));
        when(jdbc.queryForObject(startsWith("select count(*) from patients"),
                eq(Integer.class), any(), eq(organization), eq(branch))).thenReturn(1);
        when(jdbc.queryForObject(startsWith("select count(*) from doctor_profiles d join user_branches"),
                eq(Integer.class), any(), eq(organization), eq(branch))).thenReturn(1);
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
    @Test void receptionistCannotCompleteDoctorConsultationThroughGenericStatusUpdate() {
        Appointment a = appointment("WAITING"); when(repository.findForUpdate(id)).thenReturn(Optional.of(a));
        assertThatThrownBy(() -> service.updateStatus(id, "COMPLETED")).isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any());
    }
    @Test void genericStatusEndpointCannotSkipCheckInOrConsultationWorkflows() {
        for (String status : List.of("CHECKED_IN", "WAITING", "IN_CONSULTATION")) {
            assertThatThrownBy(() -> service.updateStatusFromApi(id, status))
                    .isInstanceOf(ConflictException.class)
                    .satisfies(error -> assertThat(
                            ((ConflictException) error).getCode())
                            .isEqualTo("APPOINTMENT_STATUS_WORKFLOW_REQUIRED"));
        }
        verify(repository, never()).findForUpdate(any());
    }

    @Test void doctorProfileResolutionIsScopedAndRejectsAmbiguousResults() {
        UUID userId = UUID.randomUUID();
        UUID doctorId = UUID.randomUUID();
        when(auth.currentUserId()).thenReturn(userId);
        when(jdbc.queryForList(anyString(), eq(UUID.class), any(Object[].class)))
                .thenReturn(List.of(doctorId));

        assertThat(service.resolveCurrentDoctorProfileId()).isEqualTo(doctorId);
        org.mockito.ArgumentCaptor<String> sql = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(jdbc).queryForList(sql.capture(), eq(UUID.class), any(Object[].class));
        assertThat(sql.getValue()).contains(
                "u.organization_id=?", "ub.branch_id=?", "ub.status='ACTIVE'",
                "ur.branch_id=?", "r.code='DOCTOR'");

        when(jdbc.queryForList(anyString(), eq(UUID.class), any(Object[].class)))
                .thenReturn(List.of(doctorId, UUID.randomUUID()));
        assertThatThrownBy(service::resolveCurrentDoctorProfileId)
            .isInstanceOf(ConflictException.class)
                .satisfies(error -> assertThat(
                    ((ConflictException) error).getCode())
                        .isEqualTo("DOCTOR_PROFILE_AMBIGUOUS"));
    }

    @Test void bookedCanBeConfirmedAndCancellationNeedsDedicatedPermission() {
        Appointment a = appointment("BOOKED"); when(repository.findForUpdate(id)).thenReturn(Optional.of(a));
        when(repository.save(a)).thenReturn(a);
        assertThat(service.updateStatus(id, "CONFIRMED").status()).isEqualTo("CONFIRMED");
        assertThat(service.updateStatus(id, "CANCELLED").status()).isEqualTo("CANCELLED");
        verify(auth).requirePermission("APPOINTMENT_CANCEL");
        verify(appointmentBilling).cancelUnpaidAppointmentBill(a);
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

    @Test void superAdminCanUseLegitimateNonClinicalAppointmentStatusOperationsInScope() {
        Appointment a = appointment("BOOKED");
        when(auth.hasRole("SUPER_ADMIN")).thenReturn(true);
        when(repository.findForUpdate(id)).thenReturn(Optional.of(a));
        when(repository.save(a)).thenReturn(a);

        assertThat(service.updateStatus(id, "CONFIRMED").status()).isEqualTo("CONFIRMED");
        verify(auth).requirePermission("APPOINTMENT_UPDATE");
    }
}
