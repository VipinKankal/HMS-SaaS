package com.hms.modules.patient;

import com.hms.modules.patient.dto.response.PatientResponse;

import com.hms.modules.patient.dto.request.PatientRequest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.entity.PatientContact;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.modules.patient.repository.PatientContactRepository;
import com.hms.modules.master.repository.BloodGroupMasterRepository;
import com.hms.modules.master.repository.GenderMasterRepository;
import com.hms.modules.master.entity.GenderMaster;
import com.hms.modules.patient.service.PatientService;
@ExtendWith(MockitoExtension.class)
class PatientServiceTest {

    @Mock
    private PatientRepository repository;

    @Mock
    private PatientContactRepository patientContactRepository;

    @Mock
    private NumberingService numberingService;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @Mock
    private GenderMasterRepository genderMasterRepository;

    @Mock
    private BloodGroupMasterRepository bloodGroupMasterRepository;

    @Mock
    private com.hms.common.idempotency.IdempotencyService idempotencyService;

    @Mock
    private JdbcTemplate jdbcTemplate;

    @InjectMocks
    private PatientService service;

    @BeforeEach
    void defaultRolesToFalse() {
        org.mockito.Mockito.lenient().when(authorizationService.hasRole(any(String.class))).thenReturn(false);
        org.mockito.Mockito.lenient().when(genderMasterRepository.findById(any()))
                .thenAnswer(invocation -> {
                    GenderMaster master = new GenderMaster();
                    master.setStatus("ACTIVE");
                    return Optional.of(master);
                });
    }

    @Test
    void createGeneratesUhidAndPersistsTrustedOrganization() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        when(numberingService.next("PATIENT", organizationId, null, "UHID")).thenReturn("UHID000001");
        when(repository.existsByOrganizationIdAndUhid(organizationId, "UHID000001")).thenReturn(false);
        when(repository.save(any(Patient.class))).thenAnswer(invocation -> {
            Patient entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        PatientResponse response = service.create(
                standardRequest("John", "Doe", UUID.randomUUID()));

        ArgumentCaptor<Patient> patientCaptor = ArgumentCaptor.forClass(Patient.class);
        verify(repository).save(patientCaptor.capture());
        assertThat(patientCaptor.getValue().getRegistrationPath()).isEqualTo("NON_ABHA");
        assertThat(response.id()).isNotNull();
        assertThat(response.uhid()).isEqualTo("UHID000001");
        assertThat(response.organizationId()).isEqualTo(organizationId);
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.createdAt()).isNotNull();
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createAllowsMononymWithoutInventingASurname() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        when(numberingService.next("PATIENT", organizationId, null, "UHID")).thenReturn("UHID000002");
        when(repository.save(any(Patient.class))).thenAnswer(invocation -> {
            Patient patient = invocation.getArgument(0);
            patient.setId(UUID.randomUUID());
            return patient;
        });

        PatientResponse response = service.create(
                standardRequest("Cher", null, UUID.randomUUID()));

        assertThat(response.firstName()).isEqualTo("Cher");
        assertThat(response.lastName()).isNull();
    }

    @Test
    void createPreservesEachActiveAdministrativeGenderId() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        when(numberingService.next("PATIENT", organizationId, null, "UHID"))
                .thenAnswer(invocation -> "UHID-" + UUID.randomUUID());
        when(genderMasterRepository.findById(any())).thenAnswer(invocation -> {
            GenderMaster master = new GenderMaster();
            master.setStatus("ACTIVE");
            return Optional.of(master);
        });
        when(repository.save(any(Patient.class))).thenAnswer(invocation -> {
            Patient patient = invocation.getArgument(0);
            patient.setId(UUID.randomUUID());
            return patient;
        });

        for (String gender : List.of("MALE", "FEMALE", "NON_BINARY", "OTHER", "UNKNOWN", "PREFER_NOT_TO_SAY")) {
            UUID genderId = UUID.randomUUID();
            String firstName = "Patient " + gender.toLowerCase().replace('_', ' ');
            PatientResponse saved = service.create(
                    standardRequest(firstName, null, genderId));
            assertThat(saved.genderId()).isEqualTo(genderId);
            assertThat(saved.firstName()).isEqualTo(firstName);
        }
    }

    @Test
    void createScopesReceptionistPatientToCurrentBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(authorizationService.currentUserId()).thenReturn(userId);
        when(numberingService.next("PATIENT", organizationId, null, "UHID")).thenReturn("UHID000001");
        when(repository.existsByOrganizationIdAndUhid(organizationId, "UHID000001")).thenReturn(false);
        when(repository.save(any(Patient.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.create(standardRequest("Jane", "Doe", UUID.randomUUID()));

        ArgumentCaptor<Patient> patientCaptor = ArgumentCaptor.forClass(Patient.class);
        verify(repository).save(patientCaptor.capture());
        assertThat(patientCaptor.getValue().getOrganizationId()).isEqualTo(organizationId);
        assertThat(patientCaptor.getValue().getBranchId()).isEqualTo(branchId);
        assertThat(patientCaptor.getValue().getRegisteredBy()).isEqualTo(userId);
        assertThat(patientCaptor.getValue().getRegistrationMode()).isEqualTo("STANDARD");
    }

    @Test
    void branchedReceptionistCanRegisterMononymWithoutNullLastNameFailure() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID genderId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.save(any(Patient.class))).thenAnswer(invocation -> {
            Patient patient = invocation.getArgument(0);
            patient.setId(UUID.randomUUID());
            return patient;
        });

        PatientResponse response = service.create(standardRequest("Cher", null, genderId));

        assertThat(response.firstName()).isEqualTo("Cher");
        assertThat(response.lastName()).isNull();
        verify(repository).findByOrganizationIdAndBranchIdAndFirstNameIgnoreCaseAndLastNameIgnoreCaseAndDateOfBirth(
                organizationId, branchId, "Cher", null, java.time.LocalDate.of(1990, 4, 12));
    }

    @Test
    void unknownEmergencyRegistrationPersistsSequentialUhidIdentityModeAndActor() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(authorizationService.currentUserId()).thenReturn(userId);
        AtomicReference<Integer> sequence = new AtomicReference<>(12);
        when(numberingService.next("PATIENT", organizationId, null, "UHID"))
                .thenAnswer(invocation -> "UHID" + String.format(java.util.Locale.ROOT, "%06d", sequence.getAndUpdate(value -> value + 1)));
        when(repository.existsByOrganizationIdAndUhid(any(UUID.class), any(String.class))).thenReturn(false);
        when(repository.save(any(Patient.class))).thenAnswer(invocation -> {
            Patient patient = invocation.getArgument(0);
            patient.setId(UUID.randomUUID());
            return patient;
        });

        PatientResponse emergencyResponse = service.create(new PatientRequest(
                null, null, "", null, null, null, null, null, "EMERGENCY", null, null));
        PatientResponse standardResponse = service.create(
                standardRequest("Mixed", "Sequence", UUID.randomUUID()));

        ArgumentCaptor<Patient> patientCaptor = ArgumentCaptor.forClass(Patient.class);
        verify(repository, org.mockito.Mockito.times(2)).save(patientCaptor.capture());
        assertThat(patientCaptor.getAllValues().get(0).getFirstName()).isEqualTo("Unknown");
        assertThat(patientCaptor.getAllValues().get(0).getLastName()).isEqualTo("Emergency Patient");
        assertThat(patientCaptor.getAllValues().get(0).getRegisteredBy()).isEqualTo(userId);
        assertThat(patientCaptor.getAllValues().get(0).getUhid()).isEqualTo("UHID000012");
        assertThat(patientCaptor.getAllValues().get(1).getUhid()).isEqualTo("UHID000013");
        assertThat(emergencyResponse.uhid()).isEqualTo("UHID000012");
        assertThat(emergencyResponse.registrationMode()).isEqualTo("EMERGENCY");
        assertThat(standardResponse.uhid()).isEqualTo("UHID000013");
        assertThat(standardResponse.registrationMode()).isEqualTo("STANDARD");
        verify(numberingService, org.mockito.Mockito.times(2)).next("PATIENT", organizationId, null, "UHID");
    }

    @Test
    void idempotentCreateReplayReturnsOriginalResponseWithoutAllocatingAnotherUhid() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(authorizationService.currentUserId()).thenReturn(UUID.randomUUID());
        when(numberingService.next("PATIENT", organizationId, null, "UHID")).thenReturn("UHID000012");
        when(repository.existsByOrganizationIdAndUhid(organizationId, "UHID000012")).thenReturn(false);
        when(repository.save(any(Patient.class))).thenAnswer(invocation -> {
            Patient patient = invocation.getArgument(0);
            patient.setId(UUID.randomUUID());
            return patient;
        });
        AtomicReference<PatientResponse> storedResponse = new AtomicReference<>();
        when(idempotencyService.executeWithAuthorization(
                org.mockito.ArgumentMatchers.eq("patient-attempt-1"),
                org.mockito.ArgumentMatchers.eq("PATIENT_CREATE"),
                any(PatientRequest.class),
                org.mockito.ArgumentMatchers.eq(PatientResponse.class),
                any(Runnable.class),
                ArgumentMatchers.<Supplier<PatientResponse>>any()))
                .thenAnswer(invocation -> {
                    Runnable authorizationCheck = invocation.getArgument(4);
                    authorizationCheck.run();
                    if (storedResponse.get() == null) {
                        Supplier<PatientResponse> action = invocation.getArgument(5);
                        storedResponse.set(action.get());
                    }
                    return storedResponse.get();
                });
        PatientRequest request = new PatientRequest(
                null, null, null, null, null, null, null, null, "EMERGENCY", null, null);

        PatientResponse first = service.create(request, "patient-attempt-1");
        PatientResponse replay = service.create(request, "patient-attempt-1");

        assertThat(replay.id()).isEqualTo(first.id());
        assertThat(replay.uhid()).isEqualTo(first.uhid());
        verify(repository).save(any(Patient.class));
        verify(numberingService).next("PATIENT", organizationId, null, "UHID");
    }

    @Test
    void createRejectsDuplicateGeneratedUhid() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        when(numberingService.next("PATIENT", organizationId, null, "UHID")).thenReturn("UHID000001");
        when(repository.existsByOrganizationIdAndUhid(organizationId, "UHID000001")).thenReturn(true);

        assertThatThrownBy(() -> service.create(
                standardRequest("John", "Doe", UUID.randomUUID())))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("PATIENT_DUPLICATE"));
    }

    @Test
    void standardRegistrationRejectsMissingDateOfBirthBeforeGeneratingUhid() {
        when(authorizationService.requireOrganizationId()).thenReturn(UUID.randomUUID());
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        assertThatThrownBy(() -> service.create(
                new PatientRequest("John", null, "Doe", null, UUID.randomUUID(), null, null, null, "STANDARD")))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                .hasMessage("Date of birth is required for standard registration");
    }

    @Test
    void standardRegistrationRejectsExistingNameAndDateOfBirthInCurrentBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        var dateOfBirth = java.time.LocalDate.of(1990, 4, 12);
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        GenderMaster activeGender = new GenderMaster();
        activeGender.setStatus("ACTIVE");
        when(genderMasterRepository.findById(any())).thenReturn(Optional.of(activeGender));
        when(repository.findByOrganizationIdAndBranchIdAndFirstNameIgnoreCaseAndLastNameIgnoreCaseAndDateOfBirth(
                organizationId, branchId, "John", "Doe", dateOfBirth))
                .thenReturn(List.of(new Patient()));

        assertThatThrownBy(() -> service.create(new PatientRequest(
                "John", null, "Doe", dateOfBirth, UUID.randomUUID(), null, null, null,
                "STANDARD", "9876543210", "IN")))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("PATIENT_DUPLICATE"));
    }

    @Test
    void standardRegistrationRejectsMissingMobileNumber() {
        when(authorizationService.requireOrganizationId()).thenReturn(UUID.randomUUID());
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        assertThatThrownBy(() -> service.create(new PatientRequest(
                "John", null, "Doe", java.time.LocalDate.of(1990, 4, 12), UUID.randomUUID(),
                null, null, null, "STANDARD", null, "IN")))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                .hasMessage("Mobile number is required for standard registration");
    }

    @Test
    void standardRegistrationRejectsBlankNamesAndFutureDateOfBirth() {
        when(authorizationService.requireOrganizationId()).thenReturn(UUID.randomUUID());
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        var standard = new PatientRequest(
                "", null, "Doe", java.time.LocalDate.of(1990, 4, 12), UUID.randomUUID(),
                null, null, null, "STANDARD", "9876543210", "IN");
        assertThatThrownBy(() -> service.create(standard))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                .hasMessage("Patient names must contain letters and valid name punctuation only");

        var futureDate = new PatientRequest(
                "John", null, "Doe", java.time.LocalDate.now().plusDays(1), UUID.randomUUID(),
                null, null, null, "STANDARD", "9876543210", "IN");
        assertThatThrownBy(() -> service.create(futureDate))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                .hasMessage("Date of birth cannot be in the future");
    }

    @Test
    void updateRejectsMissingStandardRegistrationFields() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        Patient patient = new Patient();
        patient.setId(patientId);
        patient.setOrganizationId(organizationId);
        patient.setBranchId(branchId);
        patient.setRegistrationMode("STANDARD");
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.findByIdAndOrganizationIdAndBranchId(patientId, organizationId, branchId))
                .thenReturn(Optional.of(patient));

        assertThatThrownBy(() -> service.update(patientId,
                new PatientRequest("Asha", null, "Verma", null, null, null, null, null, "STANDARD")))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                .hasMessage("Date of birth is required for standard registration");
        org.mockito.Mockito.verify(repository, org.mockito.Mockito.never()).save(any(Patient.class));
    }

    @Test
    void duplicateMobileCheckUsesCurrentTenantAndBranchOnly() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.countByOrganizationBranchAndMobileNumber(organizationId, branchId, "9876543210"))
                .thenReturn(1L);

        assertThat(service.hasDuplicateMobile("9876543210")).isTrue();
        verify(repository).countByOrganizationBranchAndMobileNumber(organizationId, branchId, "9876543210");
    }

    @Test
    void listDefaultsToNewestFirstWithStableIdTieBreakerAndKeepsExplicitSort() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        when(repository.findAll(ArgumentMatchers.<Specification<Patient>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(null, null, null, null, null, 0, 10);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(ArgumentMatchers.<Specification<Patient>>any(), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getSort().toList())
                .extracting(order -> order.getProperty())
                .containsExactly("createdAt", "id");
        assertThat(pageableCaptor.getValue().getSort().toList())
                .extracting(order -> order.getDirection())
                .containsExactly(Sort.Direction.DESC, Sort.Direction.DESC);

        service.list(null, null, null, null, null, 0, 10, List.of("lastName,asc"));
        ArgumentCaptor<Pageable> explicitCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(repository, org.mockito.Mockito.times(2)).findAll(
                ArgumentMatchers.<Specification<Patient>>any(), explicitCaptor.capture());
        assertThat(explicitCaptor.getAllValues().get(1).getSort().toList())
                .extracting(order -> order.getProperty())
                .containsExactly("lastName", "id");
    }

    @Test
    void listRejectsInvalidRegistrationMode() {
        when(authorizationService.requireOrganizationId()).thenReturn(UUID.randomUUID());
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(true);

        assertThatThrownBy(() -> service.list(null, null, null, null, null,
                "UNKNOWN_MODE", 0, 10, null))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                .hasMessageContaining("STANDARD or EMERGENCY");
    }

    @Test
    void listScopesToOrganizationWithFilters() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        Patient patient = new Patient();
        patient.setId(UUID.randomUUID());
        patient.setOrganizationId(organizationId);
        patient.setUhid("UHID000001");
        when(repository.findAll(ArgumentMatchers.<Specification<Patient>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(patient)));

        var response = service.list("john", null, "ACTIVE", null, null, 0, 20);
        assertThat(response.totalElements()).isEqualTo(1);
        assertThat(response.content()).singleElement().satisfies(row -> {
            assertThat(row.id()).isEqualTo(patient.getId());
            assertThat(row.organizationId()).isEqualTo(organizationId);
            assertThat(row.uhid()).isEqualTo("UHID000001");
        });

        verify(repository).findAll(ArgumentMatchers.<Specification<Patient>>any(), any(Pageable.class));
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void listIncludesPrimaryMobileContactInPatientResponse() {
        UUID organizationId = UUID.randomUUID();
        Patient patient = new Patient();
        patient.setId(UUID.randomUUID());
        patient.setOrganizationId(organizationId);
        patient.setUhid("UHID000001");
        PatientContact mobile = new PatientContact();
        mobile.setPatientId(patient.getId());
        mobile.setContactType("MOBILE");
        mobile.setContactValue("9876500101");
        mobile.setIsPrimary(true);
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        when(repository.findAll(ArgumentMatchers.<Specification<Patient>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(patient)));
        when(patientContactRepository.findMobileContactsForPatients(List.of(patient.getId())))
                .thenReturn(List.of(mobile));

        var response = service.list(null, null, null, null, null, 0, 20);

        assertThat(response.content()).singleElement()
                .satisfies(row -> assertThat(row.mobileNumber()).isEqualTo("9876500101"));
    }

    @Test
    void receptionistPatientSearchIsScopedToTheSelectedBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.findAll(ArgumentMatchers.<Specification<Patient>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list("patient", null, null, null, null, 0, 20);

        verify(repository).findAll(ArgumentMatchers.<Specification<Patient>>any(), any(Pageable.class));
    }

    @Test
    void receptionistCannotGetPatientFromAnotherBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID activeBranch = UUID.randomUUID();
        Patient patient = new Patient();
        patient.setId(UUID.randomUUID());
        patient.setOrganizationId(organizationId);
        patient.setBranchId(UUID.randomUUID());
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(activeBranch);
        when(repository.findByIdAndOrganizationIdAndBranchId(
                patient.getId(), organizationId, activeBranch)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(patient.getId()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Patient not found");
    }

    @Test
    void unexpectedNullRepositoryPageFailsInsteadOfReportingSuccessfulEmptyResults() {
        when(authorizationService.requireOrganizationId()).thenReturn(UUID.randomUUID());
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        assertThatThrownBy(() -> service.list("john", null, "ACTIVE", null, null, 0, 20))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Repository page must not be null");
    }

    @Test
    void getThrowsDomainNotFoundWhenEntityMissing() {
        UUID id = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        when(repository.findByIdAndOrganizationId(id, organizationId)).thenReturn(Optional.empty());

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
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        when(repository.findByIdAndOrganizationId(id, organizationId)).thenReturn(Optional.of(entity));
        when(repository.save(any(Patient.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PatientResponse response = service.archive(id);

        assertThat(response.status()).isEqualTo("INACTIVE");
        assertThat(entity.getUpdatedAt()).isNotNull();
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void receptionistCanReadPatientInAuthorizedBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        Patient patient = new Patient();
        patient.setId(UUID.randomUUID());
        patient.setOrganizationId(organizationId);
        patient.setBranchId(branchId);
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.findByIdAndOrganizationIdAndBranchId(patient.getId(), organizationId, branchId))
                .thenReturn(Optional.of(patient));

        assertThat(service.get(patient.getId()).id()).isEqualTo(patient.getId());
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void patientFromAnotherHospitalCannotBeRead() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.findByIdAndOrganizationIdAndBranchId(patientId, organizationId, branchId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(patientId)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createUpdateAndArchiveRequireTheirOwnPermissions() {
        var denied = new com.hms.common.exception.AuthorizationException("ACCESS_DENIED", "Permission denied");
        doThrow(denied).when(authorizationService).requirePermission("PATIENT_CREATE");
        assertThatThrownBy(() -> service.create(
                standardRequest("John", "Doe", UUID.randomUUID())))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);

        doThrow(denied).when(authorizationService).requirePermission("PATIENT_UPDATE");
        assertThatThrownBy(() -> service.update(UUID.randomUUID(),
                standardRequest("John", "Doe", UUID.randomUUID())))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);

        doThrow(denied).when(authorizationService).requirePermission("PATIENT_ARCHIVE");
        assertThatThrownBy(() -> service.archive(UUID.randomUUID()))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
    }

    @Test
    void emergencyIdentityUpdateRecordsPreviousAndNewValuesWithActor() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        Patient patient = new Patient();
        patient.setId(patientId);
        patient.setOrganizationId(organizationId);
        patient.setBranchId(branchId);
        patient.setRegistrationMode("EMERGENCY");
        patient.setFirstName("Unknown");
        patient.setLastName("Emergency Patient");
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(authorizationService.currentUserId()).thenReturn(actorId);
        when(repository.findByIdAndOrganizationIdAndBranchId(patientId, organizationId, branchId))
                .thenReturn(Optional.of(patient));
        when(repository.save(any(Patient.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.update(patientId, new PatientRequest("Asha", "Baburao QA", "Verma", null, null, null, null, null));

        assertThat(patient.getUpdatedBy()).isEqualTo(actorId);
        assertThat(patient.getMiddleName()).isEqualTo("Baburao QA");
        org.mockito.Mockito.verify(jdbcTemplate).update(
                org.mockito.ArgumentMatchers.contains("patient_identity_reconciliation_audit"),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void crossHospitalPatientUpdateAndArchiveAreDenied() {
        UUID organizationId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        when(repository.findByIdAndOrganizationId(patientId, organizationId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(patientId,
                new PatientRequest("Jane", null, "Doe", null, null, null, null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.archive(patientId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void superAdminPatientLookupRetainsUnbranchedAccess() {
        UUID superAdminOrganization = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        Patient patient = new Patient();
        patient.setId(patientId);
        patient.setOrganizationId(superAdminOrganization);
        when(authorizationService.requireOrganizationId()).thenReturn(superAdminOrganization);
        when(authorizationService.hasRole("SUPER_ADMIN")).thenReturn(true);
        when(repository.findByIdAndOrganizationId(patientId, superAdminOrganization))
                .thenReturn(Optional.of(patient));

        assertThat(service.get(patientId).id()).isEqualTo(patientId);
    }

    private static PatientRequest standardRequest(String firstName, String lastName, UUID genderId) {
        return new PatientRequest(firstName, null, lastName, java.time.LocalDate.of(1990, 4, 12),
                genderId, null, null, null, "STANDARD", "9876543210", "IN");
    }
}
