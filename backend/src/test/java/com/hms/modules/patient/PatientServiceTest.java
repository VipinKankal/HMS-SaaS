package com.hms.modules.patient;

import com.hms.modules.patient.dto.response.PatientResponse;

import com.hms.modules.patient.dto.request.PatientRequest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.modules.patient.service.PatientService;
@ExtendWith(MockitoExtension.class)
class PatientServiceTest {

    @Mock
    private PatientRepository repository;

    @Mock
    private NumberingService numberingService;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private PatientService service;

    @Test
    void createGeneratesUhidAndPersistsTrustedOrganization() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(numberingService.next("PATIENT", organizationId, null, "UHID")).thenReturn("UHID000001");
        when(repository.existsByOrganizationIdAndUhid(organizationId, "UHID000001")).thenReturn(false);
        when(repository.save(any(Patient.class))).thenAnswer(invocation -> {
            Patient entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        PatientResponse response = service.create(
                new PatientRequest("John", null, "Doe", null, null, null, null, null));

        assertThat(response.id()).isNotNull();
        assertThat(response.uhid()).isEqualTo("UHID000001");
        assertThat(response.organizationId()).isEqualTo(organizationId);
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.createdAt()).isNotNull();
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createRejectsDuplicateGeneratedUhid() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(numberingService.next("PATIENT", organizationId, null, "UHID")).thenReturn("UHID000001");
        when(repository.existsByOrganizationIdAndUhid(organizationId, "UHID000001")).thenReturn(true);

        assertThatThrownBy(() -> service.create(
                new PatientRequest("John", null, "Doe", null, null, null, null, null)))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("PATIENT_DUPLICATE"));
    }

    @Test
    void listScopesToOrganizationWithFilters() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        Patient patient = new Patient();
        patient.setId(UUID.randomUUID());
        patient.setOrganizationId(organizationId);
        patient.setUhid("UHID000001");
        when(repository.searchWithContactsAndIdentifiers(eq(organizationId), isNull(), eq("john"), any(), eq("ACTIVE"), any(), any(),
                any(Pageable.class))).thenReturn(new PageImpl<>(List.of(patient)));

        var response = service.list("john", null, "ACTIVE", null, null, 0, 20);
        assertThat(response.totalElements()).isEqualTo(1);
        assertThat(response.content()).singleElement().satisfies(row -> {
            assertThat(row.id()).isEqualTo(patient.getId());
            assertThat(row.organizationId()).isEqualTo(organizationId);
            assertThat(row.uhid()).isEqualTo("UHID000001");
        });

        verify(repository).searchWithContactsAndIdentifiers(eq(organizationId), isNull(), eq("john"), any(), eq("ACTIVE"), any(), any(),
                any(Pageable.class));
    }

    @Test
    void receptionistPatientSearchIsScopedToTheSelectedBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(true);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.searchWithContactsAndIdentifiers(eq(organizationId), eq(branchId), eq("patient"), any(), any(), any(), any(),
                any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        service.list("patient", null, null, null, null, 0, 20);

        verify(repository).searchWithContactsAndIdentifiers(eq(organizationId), eq(branchId), eq("patient"), any(), any(), any(), any(),
                any(Pageable.class));
    }

    @Test
    void receptionistCannotGetPatientFromAnotherBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID activeBranch = UUID.randomUUID();
        Patient patient = new Patient();
        patient.setId(UUID.randomUUID());
        patient.setOrganizationId(organizationId);
        patient.setBranchId(UUID.randomUUID());
        when(repository.findById(patient.getId())).thenReturn(Optional.of(patient));
        when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(true);
        when(authorizationService.requireBranchId()).thenReturn(activeBranch);

        assertThatThrownBy(() -> service.get(patient.getId()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Patient not found");
    }

    @Test
    void unexpectedNullRepositoryPageFailsInsteadOfReportingSuccessfulEmptyResults() {
        when(authorizationService.requireOrganizationId()).thenReturn(UUID.randomUUID());
        assertThatThrownBy(() -> service.list("john", null, "ACTIVE", null, null, 0, 20))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Repository page must not be null");
    }

    @Test
    void getThrowsDomainNotFoundWhenEntityMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("PATIENT_NOT_FOUND"));
    }

    @Test
    void archiveMarksPatientInactive() {
        UUID id = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        Patient entity = new Patient();
        entity.setId(id);
        entity.setOrganizationId(organizationId);
        entity.setStatus("ACTIVE");
        when(repository.findById(id)).thenReturn(Optional.of(entity));
        when(repository.save(any(Patient.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PatientResponse response = service.archive(id);

        assertThat(response.status()).isEqualTo("INACTIVE");
        assertThat(entity.getUpdatedAt()).isNotNull();
        verify(authorizationService).requireOrganizationMatch(organizationId);
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }
}
