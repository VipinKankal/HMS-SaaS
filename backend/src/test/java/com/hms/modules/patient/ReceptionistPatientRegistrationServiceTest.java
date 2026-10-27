package com.hms.modules.patient;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.patient.dto.request.ReceptionistPatientRegistrationRequest;
import com.hms.modules.patient.dto.response.ReceptionistPatientRegistrationResponse;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.entity.PatientContact;
import com.hms.modules.patient.entity.PatientFamilyRelationship;
import com.hms.modules.patient.entity.PatientIdentifier;
import com.hms.modules.patient.repository.PatientContactRepository;
import com.hms.modules.patient.repository.PatientFamilyRelationshipRepository;
import com.hms.modules.patient.repository.PatientIdentifierRepository;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.modules.master.repository.GenderMasterRepository;
import com.hms.modules.master.entity.GenderMaster;
import com.hms.modules.patient.service.ReceptionistPatientRegistrationService;
import com.hms.security.AuthorizationService;

@ExtendWith(MockitoExtension.class)
class ReceptionistPatientRegistrationServiceTest {

    @Mock private PatientRepository patients;
    @Mock private PatientContactRepository contacts;
    @Mock private PatientIdentifierRepository identifiers;
    @Mock private PatientFamilyRelationshipRepository relationships;
    @Mock private NumberingService numbering;
    @Mock private AuthorizationService auth;
    @Mock private AuditService audit;
    @Mock private GenderMasterRepository genders;

    @InjectMocks
    private ReceptionistPatientRegistrationService service;

    private static final UUID ORG_ID = UUID.randomUUID();
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID BRANCH_ID = UUID.randomUUID();
    private static final UUID GENDER_ID = UUID.randomUUID();

    private ReceptionistPatientRegistrationRequest baseRequest() {
        return new ReceptionistPatientRegistrationRequest(
                "John", "Doe", LocalDate.of(1990, 1, 1), null, GENDER_ID,
                "+91-9876543210", null, "john@example.test",
                "123 Main St", "Springfield", "IL", "62701",
                "AADHAAR", "123456789012", null,
                "Emergency Contact", "+91-9876543211", "Spouse",
                "Jane Doe",
                "NON_ABHA", null, null
        );
    }

    private void mockAuth() {
        org.mockito.Mockito.doReturn(ORG_ID).when(auth).requireOrganizationId();
        var user = new com.hms.security.AuthenticatedUser(
                USER_ID, null, ORG_ID, BRANCH_ID,
                java.util.Set.of("RECEPTIONIST"), java.util.Set.of("RECEP_PATIENT_CREATE"), 0L);
        org.mockito.Mockito.doReturn(user).when(auth).currentUser();
        org.mockito.Mockito.doReturn(USER_ID).when(auth).currentUserId();
    }

    private void mockNumbering() {
        lenient().when(numbering.next("PATIENT", ORG_ID, null, "UHID")).thenReturn("UHID000001");
    }

    private void mockRepositories() {
        GenderMaster activeGender = new GenderMaster();
        activeGender.setStatus("ACTIVE");
        lenient().when(genders.findById(GENDER_ID)).thenReturn(Optional.of(activeGender));
        lenient().when(contacts.save(any(PatientContact.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(identifiers.save(any(PatientIdentifier.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(relationships.existsByOrganizationIdAndPatientIdAndRelatedPatientIdAndRelationshipType(any(), any(), any(), any())).thenReturn(false);
    }

    private void mockPatientSave() {
        lenient().when(patients.save(any(Patient.class))).thenAnswer(inv -> {
            Patient entity = inv.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });
    }

    @Test
    void registerCreatesPatientWithAllApprovedFields() {
        mockAuth(); mockNumbering(); mockRepositories(); mockPatientSave();
        lenient().when(contacts.findByOrganizationIdAndContactTypeAndContactValue(eq(ORG_ID), eq("MOBILE"), any())).thenReturn(Optional.empty());
        lenient().when(identifiers.findByOrganizationIdAndIdentifierTypeAndIdentifierValue(eq(ORG_ID), eq("AADHAAR"), any())).thenReturn(Optional.empty());
        lenient().when(identifiers.findByOrganizationIdAndIdentifierTypeAndIdentifierValue(eq(ORG_ID), eq("ABHA"), any())).thenReturn(Optional.empty());

        ReceptionistPatientRegistrationResponse response = service.register(baseRequest());

        assertThat(response.patientId()).isNotNull();
        assertThat(response.patientName()).isEqualTo("John Doe");
        assertThat(response.uhid()).isEqualTo("UHID000001");
        assertThat(response.familyLinkStatus()).isEqualTo("NOT_REQUESTED");
        assertThat(response.duplicateCheckPerformed()).isTrue();
        verify(audit).record(any(com.hms.modules.audit.service.AuditService.AuditEntry.class));
    }

    @Test
    void registerRejectsMissingDobEvenWhenLegacyEstimatedAgeIsSupplied() {
        org.mockito.Mockito.doReturn(ORG_ID).when(auth).requireOrganizationId();

        ReceptionistPatientRegistrationRequest withAge = new ReceptionistPatientRegistrationRequest(
                "John", null, null, 45, GENDER_ID,
                null, null, null, null, null, null, null,
                null, null, null, null, null, null, null,
                "NON_ABHA", null, null
        );

        assertThatThrownBy(() -> service.register(withAge))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Date of birth");
    }

    @Test
    void registerAbhaPathRequiresAbhaNumber() {
        mockAuth(); mockNumbering(); mockRepositories(); mockPatientSave();

        ReceptionistPatientRegistrationRequest abhaReq = new ReceptionistPatientRegistrationRequest(
                "John", "Doe", LocalDate.of(1990, 1, 1), null, GENDER_ID,
                null, null, null, null, null, null, null,
                null, null, "ABHA1234567890",
                null, null, null, null,
                "ABHA", null, null
        );

        ReceptionistPatientRegistrationResponse response = service.register(abhaReq);
        assertThat(response.patientId()).isNotNull();
    }

    @Test
    void registerCreatesFamilyLinkWhenRelatedPatientSupplied() {
        mockAuth(); mockNumbering(); mockRepositories(); mockPatientSave();
        lenient().when(contacts.findByOrganizationIdAndContactTypeAndContactValue(eq(ORG_ID), eq("MOBILE"), any())).thenReturn(Optional.empty());
        lenient().when(identifiers.findByOrganizationIdAndIdentifierTypeAndIdentifierValue(eq(ORG_ID), eq("AADHAAR"), any())).thenReturn(Optional.empty());
        lenient().when(identifiers.findByOrganizationIdAndIdentifierTypeAndIdentifierValue(eq(ORG_ID), eq("ABHA"), any())).thenReturn(Optional.empty());

        UUID relatedId = UUID.randomUUID();
        Patient related = new Patient();
        related.setId(relatedId);
        related.setOrganizationId(ORG_ID);
        related.setFirstName("Alice");
        related.setLastName("Smith");

        ReceptionistPatientRegistrationRequest withFamily = new ReceptionistPatientRegistrationRequest(
                "John", "Doe", LocalDate.of(1990, 1, 1), null, GENDER_ID,
                null, null, null, null, null, null, null,
                null, null, null,
                null, null, null, null,
                "NON_ABHA", relatedId, "FATHER"
        );

        lenient().when(patients.findById(relatedId)).thenReturn(Optional.of(related));

        ReceptionistPatientRegistrationResponse response = service.register(withFamily);

        assertThat(response.familyLinkStatus()).isEqualTo("CONFIRMED");
        verify(relationships).save(any(PatientFamilyRelationship.class));
    }

    @Test
    void registerRejectsSelfLink() {
        mockAuth(); mockNumbering(); mockRepositories();

        UUID patientId = UUID.randomUUID();
        Patient selfPatient = new Patient();
        selfPatient.setId(patientId);
        selfPatient.setOrganizationId(ORG_ID);

        lenient().when(patients.save(any(Patient.class))).thenAnswer(inv -> {
            Patient entity = inv.getArgument(0);
            entity.setId(patientId);
            return entity;
        });
        lenient().when(patients.findById(patientId)).thenReturn(Optional.of(selfPatient));

        ReceptionistPatientRegistrationRequest selfLink = new ReceptionistPatientRegistrationRequest(
                "John", "Doe", LocalDate.of(1990, 1, 1), null, GENDER_ID,
                null, null, null, null, null, null, null,
                null, null, null,
                null, null, null, null,
                "NON_ABHA", patientId, "FATHER"
        );

        assertThatThrownBy(() -> service.register(selfLink))
                .isInstanceOf(IllegalArgumentException.class)
                .satisfies(ex -> assertThat(ex.getMessage()).contains("themself"));
    }

    @Test
    void registerPreventsDuplicateFamilyLink() {
        mockAuth(); mockNumbering(); mockRepositories(); mockPatientSave();
        lenient().when(contacts.findByOrganizationIdAndContactTypeAndContactValue(eq(ORG_ID), eq("MOBILE"), any())).thenReturn(Optional.empty());
        lenient().when(identifiers.findByOrganizationIdAndIdentifierTypeAndIdentifierValue(eq(ORG_ID), eq("AADHAAR"), any())).thenReturn(Optional.empty());
        lenient().when(identifiers.findByOrganizationIdAndIdentifierTypeAndIdentifierValue(eq(ORG_ID), eq("ABHA"), any())).thenReturn(Optional.empty());

        UUID patientId = UUID.randomUUID();
        UUID relatedId = UUID.randomUUID();
        Patient related = new Patient();
        related.setId(relatedId);
        related.setOrganizationId(ORG_ID);

        lenient().when(patients.save(any(Patient.class))).thenAnswer(inv -> {
            Patient entity = inv.getArgument(0);
            entity.setId(patientId);
            return entity;
        });
        lenient().when(patients.findById(relatedId)).thenReturn(Optional.of(related));
        lenient().when(relationships.existsByOrganizationIdAndPatientIdAndRelatedPatientIdAndRelationshipType(eq(ORG_ID), eq(patientId), eq(relatedId), eq("FATHER"))).thenReturn(true);

        ReceptionistPatientRegistrationRequest withFamily = new ReceptionistPatientRegistrationRequest(
                "John", "Doe", LocalDate.of(1990, 1, 1), null, GENDER_ID,
                null, null, null, null, null, null, null,
                null, null, null,
                null, null, null, null,
                "NON_ABHA", relatedId, "FATHER"
        );

        assertThatThrownBy(() -> service.register(withFamily))
                .isInstanceOf(IllegalStateException.class)
                .satisfies(ex -> assertThat(ex.getMessage()).contains("already exists"));
    }

    @Test
    void registerRejectsRelatedPatientFromDifferentOrganization() {
        mockAuth(); mockNumbering(); mockRepositories(); mockPatientSave();

        UUID patientId = UUID.randomUUID();
        UUID relatedId = UUID.randomUUID();
        Patient related = new Patient();
        related.setId(relatedId);
        related.setOrganizationId(UUID.randomUUID());

        lenient().when(patients.save(any(Patient.class))).thenAnswer(inv -> {
            Patient entity = inv.getArgument(0);
            entity.setId(patientId);
            return entity;
        });
        lenient().when(patients.findById(relatedId)).thenReturn(Optional.of(related));

        ReceptionistPatientRegistrationRequest withFamily = new ReceptionistPatientRegistrationRequest(
                "John", "Doe", LocalDate.of(1990, 1, 1), null, GENDER_ID,
                null, null, null, null, null, null, null,
                null, null, null,
                null, null, null, null,
                "NON_ABHA", relatedId, "FATHER"
        );

        assertThatThrownBy(() -> service.register(withFamily))
                .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
    }

    @Test
    void registerDetectsMobileDuplicateCandidate() {
        mockAuth(); mockNumbering(); mockRepositories(); mockPatientSave();

        UUID existingPatientId = UUID.randomUUID();
        PatientContact mobileContact = new PatientContact();
        mobileContact.setPatientId(existingPatientId);
        mobileContact.setContactType("MOBILE");
        mobileContact.setContactValue("+919876543210");

        Patient existingPatient = new Patient();
        existingPatient.setId(existingPatientId);
        existingPatient.setUhid("UHID999999");
        existingPatient.setFirstName("Existing");
        existingPatient.setLastName("Patient");

        lenient().when(contacts.findByOrganizationIdAndContactTypeAndContactValue(eq(ORG_ID), eq("MOBILE"), eq("+919876543210"))).thenReturn(Optional.of(mobileContact));
        lenient().when(patients.findById(existingPatientId)).thenReturn(Optional.of(existingPatient));
        lenient().when(identifiers.findByOrganizationIdAndIdentifierTypeAndIdentifierValue(eq(ORG_ID), eq("AADHAAR"), any())).thenReturn(Optional.empty());
        lenient().when(identifiers.findByOrganizationIdAndIdentifierTypeAndIdentifierValue(eq(ORG_ID), eq("ABHA"), any())).thenReturn(Optional.empty());

        ReceptionistPatientRegistrationResponse response = service.register(baseRequest());

        assertThat(response.duplicateCandidates()).hasSize(1);
        assertThat(response.duplicateCandidates().get(0).get("matchField")).isEqualTo("mobileNumber");
        assertThat(response.duplicateCandidates().get(0).get("uhid")).isEqualTo("UHID999999");
    }

    @Test
    void registerDetectsAadhaarDuplicateCandidate() {
        mockAuth(); mockNumbering(); mockRepositories(); mockPatientSave();

        UUID existingPatientId = UUID.randomUUID();
        PatientIdentifier aadhaarId = new PatientIdentifier();
        aadhaarId.setPatientId(existingPatientId);
        aadhaarId.setIdentifierType("AADHAAR");
        aadhaarId.setIdentifierValue("123456789012");

        Patient existingPatient = new Patient();
        existingPatient.setId(existingPatientId);
        existingPatient.setUhid("UHID888888");
        existingPatient.setFirstName("Aadhaar");
        existingPatient.setLastName("Patient");

        lenient().when(contacts.findByOrganizationIdAndContactTypeAndContactValue(eq(ORG_ID), eq("MOBILE"), any())).thenReturn(Optional.empty());
        lenient().when(identifiers.findByOrganizationIdAndIdentifierTypeAndIdentifierValue(eq(ORG_ID), eq("AADHAAR"), eq("123456789012"))).thenReturn(Optional.of(aadhaarId));
        lenient().when(patients.findById(existingPatientId)).thenReturn(Optional.of(existingPatient));
        lenient().when(identifiers.findByOrganizationIdAndIdentifierTypeAndIdentifierValue(eq(ORG_ID), eq("ABHA"), any())).thenReturn(Optional.empty());

        ReceptionistPatientRegistrationRequest req = baseRequest();
        ReceptionistPatientRegistrationResponse response = service.register(req);

        assertThat(response.duplicateCandidates()).hasSize(1);
        assertThat(response.duplicateCandidates().get(0).get("matchField")).isEqualTo("identityDocument");
    }

    @Test
    void registerDoesNotBlockOnSharedMobile() {
        mockAuth(); mockNumbering(); mockRepositories(); mockPatientSave();

        UUID existingPatientId = UUID.randomUUID();
        PatientContact mobileContact = new PatientContact();
        mobileContact.setPatientId(existingPatientId);
        mobileContact.setContactType("MOBILE");
        mobileContact.setContactValue("+919876543210");

        lenient().when(contacts.findByOrganizationIdAndContactTypeAndContactValue(eq(ORG_ID), eq("MOBILE"), eq("+919876543210"))).thenReturn(Optional.of(mobileContact));
        lenient().when(patients.findById(existingPatientId)).thenReturn(Optional.of(new Patient()));
        lenient().when(identifiers.findByOrganizationIdAndIdentifierTypeAndIdentifierValue(eq(ORG_ID), eq("AADHAAR"), any())).thenReturn(Optional.empty());
        lenient().when(identifiers.findByOrganizationIdAndIdentifierTypeAndIdentifierValue(eq(ORG_ID), eq("ABHA"), any())).thenReturn(Optional.empty());

        ReceptionistPatientRegistrationResponse response = service.register(baseRequest());

        assertThat(response.patientId()).isNotNull();
        assertThat(response.duplicateCandidates()).hasSize(1);
    }

    @Test
    void registerDetectsSameNameAndDateOfBirthCandidate() {
        mockAuth(); mockNumbering(); mockRepositories(); mockPatientSave();
        Patient existing = new Patient(); existing.setId(UUID.randomUUID()); existing.setUhid("UHID777777"); existing.setFirstName("John"); existing.setLastName("Doe");
        lenient().when(contacts.findByOrganizationIdAndContactTypeAndContactValue(eq(ORG_ID), eq("MOBILE"), any())).thenReturn(Optional.empty());
        lenient().when(identifiers.findByOrganizationIdAndIdentifierTypeAndIdentifierValue(eq(ORG_ID), eq("AADHAAR"), any())).thenReturn(Optional.empty());
        lenient().when(identifiers.findByOrganizationIdAndIdentifierTypeAndIdentifierValue(eq(ORG_ID), eq("ABHA"), any())).thenReturn(Optional.empty());
        when(patients.findByOrganizationIdAndBranchIdAndFirstNameIgnoreCaseAndLastNameIgnoreCaseAndDateOfBirth(
                ORG_ID, BRANCH_ID, "John", "Doe", LocalDate.of(1990, 1, 1))).thenReturn(List.of(existing));

        ReceptionistPatientRegistrationResponse response = service.register(baseRequest());

        assertThat(response.duplicateCandidates()).singleElement().satisfies(candidate ->
                assertThat(candidate.get("matchField")).isEqualTo("nameAndDateOfBirth"));
    }
}
