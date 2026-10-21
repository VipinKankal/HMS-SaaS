package com.hms.modules.ipd;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.ipd.dto.request.AdmissionDoctorRequest;
import com.hms.modules.ipd.dto.response.AdmissionDoctorResponse;
import com.hms.modules.ipd.entity.AdmissionDoctor;
import com.hms.modules.ipd.repository.AdmissionDoctorRepository;
import com.hms.modules.ipd.repository.AdmissionRepository;
import com.hms.modules.ipd.service.AdmissionDoctorService;
@ExtendWith(MockitoExtension.class)
class AdmissionDoctorServiceTest {

    @Mock
    private AdmissionDoctorRepository repository;

    @Mock
    private AdmissionRepository admissionRepository;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    private AdmissionDoctorService service;

    @BeforeEach
    void setUp() {
        service = new AdmissionDoctorService(repository, admissionRepository, authorizationService, auditService);
    }

    @Test
    void addPersistsActiveAssignment() {
        UUID admissionId = UUID.randomUUID();
        UUID doctorId = UUID.randomUUID();
        when(admissionRepository.existsById(admissionId)).thenReturn(true);
        when(repository.existsByAdmissionIdAndDoctorIdAndStatus(admissionId, doctorId, "ACTIVE")).thenReturn(false);
        when(repository.save(any(AdmissionDoctor.class))).thenAnswer(invocation -> {
            AdmissionDoctor entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        AdmissionDoctorResponse response = service.add(admissionId,
                new AdmissionDoctorRequest(doctorId, "CONSULTANT", null));

        assertThat(response.id()).isNotNull();
        assertThat(response.doctorId()).isEqualTo(doctorId);
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.isPrimary()).isFalse();
        verify(auditService).record(any());
    }

    @Test
    void addRejectsDuplicateActiveAssignment() {
        UUID admissionId = UUID.randomUUID();
        UUID doctorId = UUID.randomUUID();
        when(admissionRepository.existsById(admissionId)).thenReturn(true);
        when(repository.existsByAdmissionIdAndDoctorIdAndStatus(admissionId, doctorId, "ACTIVE")).thenReturn(true);

        assertThatThrownBy(() -> service.add(admissionId, new AdmissionDoctorRequest(doctorId, null, null)))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("ADMISSION_DOCTOR_EXISTS"));
    }

    @Test
    void addThrowsWhenAdmissionMissing() {
        UUID admissionId = UUID.randomUUID();
        when(admissionRepository.existsById(admissionId)).thenReturn(false);

        assertThatThrownBy(() -> service.add(admissionId, new AdmissionDoctorRequest(UUID.randomUUID(), null, null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("ADMISSION_NOT_FOUND"));
    }

    @Test
    void removeDeactivatesAssignment() {
        UUID admissionId = UUID.randomUUID();
        UUID doctorId = UUID.randomUUID();
        AdmissionDoctor entity = new AdmissionDoctor();
        entity.setId(UUID.randomUUID());
        entity.setAdmissionId(admissionId);
        entity.setDoctorId(doctorId);
        entity.setStatus("ACTIVE");
        when(admissionRepository.existsById(admissionId)).thenReturn(true);
        when(repository.findFirstByAdmissionIdAndDoctorIdAndStatus(admissionId, doctorId, "ACTIVE"))
                .thenReturn(Optional.of(entity));
        when(repository.save(any(AdmissionDoctor.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AdmissionDoctorResponse response = service.remove(admissionId, doctorId);

        assertThat(response.status()).isEqualTo("INACTIVE");
        assertThat(response.removedAt()).isNotNull();
    }

    @Test
    void removeThrowsWhenAssignmentMissing() {
        UUID admissionId = UUID.randomUUID();
        UUID doctorId = UUID.randomUUID();
        when(admissionRepository.existsById(admissionId)).thenReturn(true);
        when(repository.findFirstByAdmissionIdAndDoctorIdAndStatus(admissionId, doctorId, "ACTIVE"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.remove(admissionId, doctorId))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("ADMISSION_DOCTOR_NOT_FOUND"));
    }

    @Test
    void listReturnsActiveDoctors() {
        UUID admissionId = UUID.randomUUID();
        AdmissionDoctor entity = new AdmissionDoctor();
        entity.setId(UUID.randomUUID());
        entity.setAdmissionId(admissionId);
        entity.setDoctorId(UUID.randomUUID());
        entity.setStatus("ACTIVE");
        entity.setAssignedAt(Instant.now());
        when(admissionRepository.existsById(admissionId)).thenReturn(true);
        when(repository.findByAdmissionIdAndStatusOrderByAssignedAtAsc(admissionId, "ACTIVE"))
                .thenReturn(List.of(entity));

        List<AdmissionDoctorResponse> responses = service.list(admissionId);

        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).doctorId()).isEqualTo(entity.getDoctorId());
    }
}
