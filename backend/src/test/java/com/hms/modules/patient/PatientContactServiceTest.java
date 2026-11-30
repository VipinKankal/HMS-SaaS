package com.hms.modules.patient;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.patient.dto.request.PatientContactRequest;
import com.hms.modules.patient.dto.response.PatientContactResponse;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.entity.PatientContact;
import com.hms.modules.patient.repository.PatientContactRepository;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.modules.patient.service.PatientContactService;
@ExtendWith(MockitoExtension.class)
class PatientContactServiceTest {

    @Mock
    private PatientContactRepository repository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private PatientContactService service;

    @Test
    void createPersistsContactAgainstPatient() {
        UUID patientId = UUID.randomUUID();
        Patient patient = patient(patientId);
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient));
        when(repository.save(any(PatientContact.class))).thenAnswer(invocation -> {
            PatientContact entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        PatientContactResponse response = service.create(patientId,
                new PatientContactRequest("MOBILE", "+919999999999", true, false));

        assertThat(response.id()).isNotNull();
        assertThat(response.patientId()).isEqualTo(patientId);
        assertThat(response.contactValue()).isEqualTo("+919999999999");
        assertThat(response.createdAt()).isNotNull();
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createThrowsWhenPatientMissing() {
        UUID patientId = UUID.randomUUID();
        when(patientRepository.findById(patientId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(patientId,
                new PatientContactRequest("MOBILE", "+919999999999", true, false)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("PATIENT_NOT_FOUND"));
    }

    @Test
    void receptionistCannotAddContactToPatientFromAnotherBranch() {
        UUID patientId = UUID.randomUUID();
        Patient patient = patient(patientId);
        patient.setBranchId(UUID.randomUUID());
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient));
        when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(true);
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());

        assertThatThrownBy(() -> service.create(patientId,
                new PatientContactRequest("MOBILE", "+919999999999", true, false)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("PATIENT_NOT_FOUND"));
    }

    @Test
    void updateThrowsWhenContactNotOwnedByPatient() {
        UUID patientId = UUID.randomUUID();
        UUID contactId = UUID.randomUUID();
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient(patientId)));
        when(repository.findByIdAndPatientId(contactId, patientId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(patientId, contactId,
                new PatientContactRequest("EMAIL", "a@b.com", false, false)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("PATIENT_CONTACT_NOT_FOUND"));
    }

    private static Patient patient(UUID id) {
        Patient patient = new Patient();
        patient.setId(id);
        patient.setOrganizationId(UUID.randomUUID());
        return patient;
    }
}
