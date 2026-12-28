package com.hms.modules.patient;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.patient.dto.request.PatientIdentifierRequest;
import com.hms.modules.patient.dto.response.PatientIdentifierResponse;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.entity.PatientIdentifier;
import com.hms.modules.patient.repository.PatientIdentifierRepository;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.modules.patient.service.PatientIdentifierService;
@ExtendWith(MockitoExtension.class)
class PatientIdentifierServiceTest {

    @Mock
    private PatientIdentifierRepository repository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @Mock
    private com.hms.common.idempotency.IdempotencyService idempotencyService;

    @InjectMocks
    private PatientIdentifierService service;

    @Test
    void createPersistsIdentifierAgainstPatient() {
        UUID patientId = UUID.randomUUID();
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient(patientId)));
        when(repository.save(any(PatientIdentifier.class))).thenAnswer(invocation -> {
            PatientIdentifier entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        PatientIdentifierResponse response = service.create(patientId,
                new PatientIdentifierRequest("AADHAAR", "1234-5678-9012", "UIDAI", true));

        assertThat(response.id()).isNotNull();
        assertThat(response.patientId()).isEqualTo(patientId);
        assertThat(response.identifierType()).isEqualTo("AADHAAR");
        assertThat(response.identifierValue()).isEqualTo("**********9012");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createThrowsWhenPatientMissing() {
        UUID patientId = UUID.randomUUID();
        when(patientRepository.findById(patientId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(patientId,
                new PatientIdentifierRequest("AADHAAR", "1234-5678-9012", "UIDAI", true)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("PATIENT_NOT_FOUND"));
    }

    @Test
    void receptionistCannotAddIdentifierToPatientFromAnotherBranch() {
        UUID patientId = UUID.randomUUID();
        Patient patient = patient(patientId);
        patient.setBranchId(UUID.randomUUID());
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient));
        when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(true);
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());

        assertThatThrownBy(() -> service.create(patientId,
                new PatientIdentifierRequest("Other Government ID", "DEMO-REG-0001", null, true)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("PATIENT_NOT_FOUND"));
    }

    @Test
    void identifierListRequiresFeaturePermissionBeforeReadingSameTenantPatient() {
        UUID patientId = UUID.randomUUID();
        doThrow(new com.hms.common.exception.AuthorizationException("ACCESS_DENIED", "Missing permission"))
                .when(authorizationService).requirePermission("PATIENT_IDENTIFIER_VIEW");

        assertThatThrownBy(() -> service.list(patientId, 0, 20))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class)
                .satisfies(exception -> assertThat(
                        ((com.hms.common.exception.AuthorizationException) exception).getCode())
                        .isEqualTo("ACCESS_DENIED"));
        verifyNoInteractions(patientRepository, repository);
    }

    @Test
    void identifierListReturnsMaskedValuesAndRecordsReadAudit() {
        UUID patientId = UUID.randomUUID();
        PatientIdentifier identifier = new PatientIdentifier();
        identifier.setId(UUID.randomUUID());
        identifier.setPatientId(patientId);
        identifier.setIdentifierType("PAN");
        identifier.setIdentifierValue("ABCDE1234F");
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient(patientId)));
        when(repository.findByPatientId(org.mockito.ArgumentMatchers.eq(patientId), any()))
                .thenReturn(new PageImpl<>(java.util.List.of(identifier)));

        var result = service.list(patientId, 0, 20);

        assertThat(result.content()).singleElement()
                .satisfies(item -> assertThat(item.identifierValue()).isEqualTo("******234F"));
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    private static Patient patient(UUID id) {
        Patient patient = new Patient();
        patient.setId(id);
        patient.setOrganizationId(UUID.randomUUID());
        return patient;
    }
}
