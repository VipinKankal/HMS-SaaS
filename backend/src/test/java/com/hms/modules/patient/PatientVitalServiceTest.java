package com.hms.modules.patient;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.patient.dto.request.PatientVitalRequest;
import com.hms.modules.patient.dto.response.PatientVitalResponse;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.entity.PatientVital;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.modules.patient.repository.PatientVitalRepository;
import com.hms.modules.patient.service.PatientVitalService;
import org.springframework.jdbc.core.JdbcTemplate;
@ExtendWith(MockitoExtension.class)
class PatientVitalServiceTest {

    @Mock
    private PatientVitalRepository repository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @Mock
    private JdbcTemplate jdbc;

    @InjectMocks
    private PatientVitalService service;

    @Test
    void recordPersistsVitalWithCurrentRecorder() {
        UUID patientId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient(patientId)));
        when(authorizationService.currentUserId()).thenReturn(userId);
        when(repository.save(any(PatientVital.class))).thenAnswer(invocation -> {
            PatientVital entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        PatientVitalResponse response = service.record(patientId, new PatientVitalRequest(
                null, null, null, new BigDecimal("98.60"), 72, 16, 120, 80,
                new BigDecimal("98.00"), new BigDecimal("70.500"), new BigDecimal("175.000"), "stable"));

        assertThat(response.id()).isNotNull();
        assertThat(response.patientId()).isEqualTo(patientId);
        assertThat(response.recordedBy()).isEqualTo(userId);
        assertThat(response.recordedAt()).isNotNull();
        assertThat(response.temperature()).isEqualByComparingTo("98.60");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void recordThrowsWhenPatientMissing() {
        UUID patientId = UUID.randomUUID();
        when(patientRepository.findById(patientId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.record(patientId, new PatientVitalRequest(
                null, null, null, null, 72, null, null, null, null, null, null, null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("PATIENT_NOT_FOUND"));
    }

    @Test
    void listByPatientScopesToPatient() {
        UUID patientId = UUID.randomUUID();
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient(patientId)));
        when(repository.findByPatientId(eq(patientId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.listByPatient(patientId, 0, 20);

        verify(repository).findByPatientId(eq(patientId), any(Pageable.class));
    }

    @Test
    void doctorVitalsAreLimitedToAssignedBranchVisits() {
        UUID patientId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Patient patient = patient(patientId);
        patient.setBranchId(branchId);
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient));
        when(authorizationService.hasRole("DOCTOR")).thenReturn(true);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(authorizationService.currentUserId()).thenReturn(userId);
        when(jdbc.queryForObject(any(String.class), eq(Integer.class), any(Object[].class))).thenReturn(1);
        when(jdbc.queryForList(any(String.class), eq(UUID.class), any(Object[].class)))
                .thenReturn(List.of(UUID.randomUUID()));
        when(repository.findByPatientIdAndOpdVisitIdIn(eq(patientId), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.listByPatient(patientId, 0, 20);

        verify(repository).findByPatientIdAndOpdVisitIdIn(eq(patientId), any(), any(Pageable.class));
        org.mockito.Mockito.verify(repository, org.mockito.Mockito.never())
                .findByPatientId(eq(patientId), any(Pageable.class));
    }

    @Test
    void doctorCannotReadAnotherBranchesPatientVitals() {
        UUID patientId = UUID.randomUUID();
        Patient patient = patient(patientId);
        patient.setBranchId(UUID.randomUUID());
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient));
        when(authorizationService.hasRole("DOCTOR")).thenReturn(true);
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());

        assertThatThrownBy(() -> service.listByPatient(patientId, 0, 20))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("PATIENT_NOT_FOUND"));
    }

    @Test
    void doctorCannotRecordVitalAgainstAnotherDoctorsVisit() {
        UUID patientId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        Patient patient = patient(patientId);
        patient.setBranchId(branchId);
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient));
        when(authorizationService.hasRole("DOCTOR")).thenReturn(true);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(authorizationService.currentUserId()).thenReturn(UUID.randomUUID());
        when(jdbc.queryForObject(any(String.class), eq(Integer.class), any(Object[].class)))
                .thenReturn(1, 0);

        assertThatThrownBy(() -> service.record(patientId, new PatientVitalRequest(
                UUID.randomUUID(), null, null, null, null, null, null, null, null, null, null, null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("PATIENT_NOT_FOUND"));
        org.mockito.Mockito.verifyNoInteractions(repository, auditService);
    }

    private static Patient patient(UUID id) {
        Patient patient = new Patient();
        patient.setId(id);
        patient.setOrganizationId(UUID.randomUUID());
        return patient;
    }
}
