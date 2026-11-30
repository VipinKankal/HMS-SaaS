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
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.patient.dto.request.PatientConsentRequest;
import com.hms.modules.patient.dto.response.PatientConsentResponse;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.entity.PatientConsent;
import com.hms.modules.patient.repository.PatientConsentRepository;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.modules.patient.service.PatientConsentService;
@ExtendWith(MockitoExtension.class)
class PatientConsentServiceTest {

    @Mock
    private PatientConsentRepository repository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private PatientConsentService service;

    @Test
    void createGrantsConsentCapturingCurrentUser() {
        UUID patientId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient(patientId)));
        when(authorizationService.currentUserId()).thenReturn(userId);
        when(repository.save(any(PatientConsent.class))).thenAnswer(invocation -> {
            PatientConsent entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        PatientConsentResponse response = service.create(patientId,
                new PatientConsentRequest("TREATMENT", "v1", null));

        assertThat(response.id()).isNotNull();
        assertThat(response.status()).isEqualTo(PatientConsentService.STATUS_GRANTED);
        assertThat(response.capturedBy()).isEqualTo(userId);
        assertThat(response.consentedAt()).isNotNull();
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void revokeMarksConsentRevoked() {
        UUID patientId = UUID.randomUUID();
        UUID consentId = UUID.randomUUID();
        PatientConsent consent = new PatientConsent();
        consent.setId(consentId);
        consent.setPatientId(patientId);
        consent.setStatus(PatientConsentService.STATUS_GRANTED);
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient(patientId)));
        when(repository.findByIdAndPatientId(consentId, patientId)).thenReturn(Optional.of(consent));
        when(repository.save(any(PatientConsent.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PatientConsentResponse response = service.revoke(patientId, consentId);

        assertThat(response.status()).isEqualTo(PatientConsentService.STATUS_REVOKED);
        assertThat(response.revokedAt()).isNotNull();
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void revokeRejectsAlreadyRevokedConsent() {
        UUID patientId = UUID.randomUUID();
        UUID consentId = UUID.randomUUID();
        PatientConsent consent = new PatientConsent();
        consent.setId(consentId);
        consent.setPatientId(patientId);
        consent.setStatus(PatientConsentService.STATUS_REVOKED);
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient(patientId)));
        when(repository.findByIdAndPatientId(consentId, patientId)).thenReturn(Optional.of(consent));

        assertThatThrownBy(() -> service.revoke(patientId, consentId))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("CONSENT_ALREADY_REVOKED"));
    }

    @Test
    void createThrowsWhenPatientMissing() {
        UUID patientId = UUID.randomUUID();
        when(patientRepository.findById(patientId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(patientId,
                new PatientConsentRequest("TREATMENT", "v1", null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("PATIENT_NOT_FOUND"));
    }

    @Test
    void receptionistCannotAddConsentToPatientFromAnotherBranch() {
        UUID patientId = UUID.randomUUID();
        Patient patient = patient(patientId);
        patient.setBranchId(UUID.randomUUID());
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient));
        when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(true);
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());

        assertThatThrownBy(() -> service.create(patientId,
                new PatientConsentRequest("PATIENT_REGISTRATION", "1", null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("PATIENT_NOT_FOUND"));
    }

    private static Patient patient(UUID id) {
        Patient patient = new Patient();
        patient.setId(id);
        patient.setOrganizationId(UUID.randomUUID());
        return patient;
    }
}
