package com.hms.modules.patient;

import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.entity.PatientContact;
import com.hms.modules.patient.entity.PatientIdentifier;
import com.hms.modules.patient.repository.PatientContactRepository;
import com.hms.modules.patient.repository.PatientIdentifierRepository;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.modules.patient.service.PatientService;
import com.hms.modules.master.repository.BloodGroupMasterRepository;
import com.hms.modules.master.repository.GenderMasterRepository;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.security.AuthorizationService;
import com.hms.testing.PostgresTestDatabase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "logging.level.root=WARN"
})
@EnabledIf("databaseAvailable")
class PatientSearchPostgresIntegrationTest {

    static boolean databaseAvailable() {
        return PostgresTestDatabase.available();
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        PostgresTestDatabase.configure(registry);
    }

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private PatientContactRepository contactRepository;

    @Autowired
    private PatientIdentifierRepository identifierRepository;

    @Autowired
    private GenderMasterRepository genderMasterRepository;

    @Autowired
    private BloodGroupMasterRepository bloodGroupMasterRepository;

    @Test
    @Transactional
    void searchesPatientFieldsContactsAndIdentifiersThroughCriteria() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();

        Patient contactPatient = savePatient(organizationId, branchId, "UHID-CONTACT-SEARCH");
        PatientContact contact = new PatientContact();
        contact.setPatientId(contactPatient.getId());
        contact.setContactType("MOBILE");
        contact.setContactValue("9876543210");
        contactRepository.saveAndFlush(contact);

        Patient identifierPatient = savePatient(organizationId, branchId, "UHID-IDENTIFIER-SEARCH");
        PatientIdentifier identifier = new PatientIdentifier();
        identifier.setPatientId(identifierPatient.getId());
        identifier.setIdentifierType("PASSPORT");
        identifier.setIdentifierValue("Identifier-Search-Value");
        identifierRepository.saveAndFlush(identifier);

        savePatient(organizationId, UUID.randomUUID(), "UHID-CONTACT-SEARCH-OTHER-BRANCH");
        savePatient(UUID.randomUUID(), branchId, "UHID-CONTACT-SEARCH-OTHER-ORG");

        PatientService service = serviceFor(organizationId, branchId);
        var contactResults = service.list("9876543210", null, null, null, null, 0, 20);
        var identifierResults = service.list("IDENTIFIER-SEARCH-VALUE", null, null, null, null, 0, 20);
        var uhidResults = service.list("UHID-CONTACT-SEARCH", null, null, null, null, 0, 20);
        var nameResults = service.list("Fixture", null, null, null, null, 0, 20);
        var mobileResults = service.list("7654", null, null, null, null, 0, 20);
        var firstPage = service.list("Fixture", null, null, null, null, 0, 1);
        var secondPage = service.list("Fixture", null, null, null, null, 1, 1);

        assertThat(contactResults.totalElements()).isEqualTo(1);
        assertThat(contactResults.content()).extracting(row -> row.id()).containsExactly(contactPatient.getId());
        assertThat(identifierResults.totalElements()).isEqualTo(1);
        assertThat(identifierResults.content()).extracting(row -> row.id()).containsExactly(identifierPatient.getId());
        assertThat(uhidResults.content()).extracting(row -> row.id()).containsExactly(contactPatient.getId());
        assertThat(nameResults.totalElements()).isEqualTo(2);
        assertThat(mobileResults.content()).extracting(row -> row.id()).containsExactly(contactPatient.getId());
        assertThat(patientRepository.countByOrganizationBranchAndMobileNumber(
                organizationId, branchId, "9876543210")).isEqualTo(1);
        assertThat(patientRepository.countByOrganizationBranchAndMobileNumber(
                organizationId, null, "9876543210")).isEqualTo(1);
        assertThat(patientRepository.countByOrganizationBranchAndMobileNumber(
                organizationId, UUID.randomUUID(), "9876543210")).isZero();
        assertThat(patientRepository.countByOrganizationBranchAndMobileNumber(
                UUID.randomUUID(), branchId, "9876543210")).isZero();
        assertThat(firstPage.totalElements()).isEqualTo(2);
        assertThat(firstPage.totalPages()).isEqualTo(2);
        assertThat(firstPage.content().get(0).id()).isNotEqualTo(secondPage.content().get(0).id());
    }

    private Patient savePatient(UUID organizationId, UUID branchId, String uhid) {
        Instant now = Instant.now();
        Patient patient = new Patient();
        patient.setOrganizationId(organizationId);
        patient.setBranchId(branchId);
        patient.setUhid(uhid);
        patient.setFirstName("Search");
        patient.setLastName("Fixture");
        patient.setRegistrationPath("NON_ABHA");
        patient.setStatus("ACTIVE");
        patient.setCreatedAt(now);
        patient.setUpdatedAt(now);
        return patientRepository.saveAndFlush(patient);
    }

    private PatientService serviceFor(UUID organizationId, UUID branchId) {
        AuthorizationService authorizationService = mock(AuthorizationService.class);
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(true);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        return new PatientService(
                patientRepository,
                mock(NumberingService.class),
                authorizationService,
                mock(AuditService.class),
                genderMasterRepository,
                bloodGroupMasterRepository,
                mock(com.hms.common.idempotency.IdempotencyService.class));
    }
}
