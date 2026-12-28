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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.sql.Timestamp;
import java.util.UUID;
import com.hms.modules.patient.dto.request.PatientRequest;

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
    private JdbcTemplate jdbcTemplate;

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
    void defaultListSortKeepsNewestPatientsAheadAcrossPages() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        Patient older = savePatient(organizationId, branchId, "UHID-OLDER");
        older.setCreatedAt(Instant.parse("2025-01-01T00:00:00Z"));
        patientRepository.saveAndFlush(older);
        Patient newer = savePatient(organizationId, branchId, "UHID-NEWER");
        newer.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        patientRepository.saveAndFlush(newer);

        PatientService service = serviceFor(organizationId, branchId);
        var firstPage = service.list(null, null, null, null, null, 0, 1);
        var secondPage = service.list(null, null, null, null, null, 1, 1);

        assertThat(firstPage.content()).extracting(row -> row.id()).containsExactly(newer.getId());
        assertThat(secondPage.content()).extracting(row -> row.id()).containsExactly(older.getId());
    }

    @Test
    @Transactional
    void registrationModeFiltersApplyBeforePaginationAndBlankReturnsAllModes() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        Patient standard = savePatient(organizationId, branchId, "UHID-MODE-STANDARD");
        standard.setRegistrationMode("STANDARD");
        patientRepository.saveAndFlush(standard);
        Patient emergency = savePatient(organizationId, branchId, "UHID-MODE-EMERGENCY");
        emergency.setRegistrationMode("EMERGENCY");
        patientRepository.saveAndFlush(emergency);
        PatientService service = serviceFor(organizationId, branchId);

        var all = service.list(null, null, null, null, null, "", 0, 10, null);
        var standardOnly = service.list(null, null, null, null, null, "STANDARD", 0, 10, null);
        var emergencyOnly = service.list(null, null, null, null, null, "EMERGENCY", 0, 10, null);

        assertThat(all.content()).extracting(row -> row.registrationMode())
                .containsExactlyInAnyOrder("STANDARD", "EMERGENCY");
        assertThat(standardOnly.content()).extracting(row -> row.id()).containsExactly(standard.getId());
        assertThat(emergencyOnly.content()).extracting(row -> row.id()).containsExactly(emergency.getId());

        var directory = service.listDirectory(null, null, null, null, null, "EMERGENCY", 0, 10, null);
        assertThat(directory.totalCount()).isEqualTo(2);
        assertThat(directory.standardCount()).isEqualTo(1);
        assertThat(directory.emergencyCount()).isEqualTo(1);
        assertThat(directory.filteredTotalElements()).isEqualTo(1);

        var searchedDirectory = service.listDirectory("MODE", null, null, null, null, "EMERGENCY", 0, 10, null);
        assertThat(searchedDirectory.totalCount()).isEqualTo(2);
        assertThat(searchedDirectory.standardCount()).isEqualTo(1);
        assertThat(searchedDirectory.emergencyCount()).isEqualTo(1);
        assertThat(searchedDirectory.filteredTotalElements()).isEqualTo(1);
    }

    @Test
    @Transactional
    void patientListReturnsLatestScopedNonCancelledVisitAndNullWhenNoVisitExists() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID otherBranchId = UUID.randomUUID();
        Patient visited = savePatient(organizationId, branchId, "UHID-LAST-VISIT");
        Patient noVisit = savePatient(organizationId, branchId, "UHID-NO-VISIT");
        Instant completedVisit = Instant.parse("2026-12-10T09:15:00Z");

        insertAppointment(organizationId, branchId, visited.getId(), "COMPLETED",
                Instant.parse("2026-11-30T08:00:00Z"), Instant.parse("2026-11-30T08:00:00Z"));
        insertAppointment(organizationId, branchId, visited.getId(), "CANCELLED",
                Instant.parse("2026-12-25T08:00:00Z"), Instant.parse("2026-12-25T08:00:00Z"));
        insertAppointment(organizationId, otherBranchId, visited.getId(), "COMPLETED",
                Instant.parse("2026-12-27T08:00:00Z"), Instant.parse("2026-12-27T08:00:00Z"));
        jdbcTemplate.update("""
                insert into opd_visits (id, organization_id, branch_id, patient_id, status,
                    check_in_at, completed_at, created_at, updated_at)
                values (?, ?, ?, ?, 'COMPLETED', ?, ?, ?, ?)
                """, UUID.randomUUID(), organizationId, branchId, visited.getId(),
                Timestamp.from(completedVisit.minusSeconds(3600)), Timestamp.from(completedVisit),
                Timestamp.from(completedVisit), Timestamp.from(completedVisit));

        var response = serviceFor(organizationId, branchId).list(null, null, null, null, null, 0, 20);

        assertThat(response.content()).filteredOn(row -> row.id().equals(visited.getId()))
                .singleElement().extracting(row -> row.lastVisitAt()).isEqualTo(completedVisit);
        assertThat(response.content()).filteredOn(row -> row.id().equals(noVisit.getId()))
                .singleElement().extracting(row -> row.lastVisitAt()).isNull();
    }

    private void insertAppointment(UUID organizationId, UUID branchId, UUID patientId,
            String status, Instant scheduledAt, Instant updatedAt) {
        jdbcTemplate.update("""
                insert into appointments (id, organization_id, branch_id, patient_id, status,
                    scheduled_start_at, created_at, updated_at)
                values (?, ?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), organizationId, branchId, patientId, status,
                Timestamp.from(scheduledAt), Timestamp.from(updatedAt), Timestamp.from(updatedAt));
    }

    @Test
    @Transactional
    void emergencyPatientMiddleNameUpdatePersistsAndReturnsOkShape() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        ensureScope(organizationId, branchId);
        ensureActor(organizationId, actorId);
        Patient emergency = savePatient(organizationId, branchId, "UHID-EMERGENCY-UPDATE");
        emergency.setRegistrationMode("EMERGENCY");
        emergency.setFirstName("Unknown");
        emergency.setMiddleName(null);
        emergency.setLastName("Emergency Patient");
        patientRepository.saveAndFlush(emergency);

        PatientService service = serviceFor(organizationId, branchId, actorId);
        var updated = service.update(emergency.getId(), new PatientRequest(
                "Unknown", "Baburao QA", "Emergency Patient", null, null, null, null, null,
                "EMERGENCY", null, null));

        assertThat(updated.uhid()).isEqualTo("UHID-EMERGENCY-UPDATE");
        assertThat(updated.registrationMode()).isEqualTo("EMERGENCY");
        assertThat(patientRepository.findById(emergency.getId()).orElseThrow().getMiddleName())
                .isEqualTo("Baburao QA");
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from patient_identity_reconciliation_audit where patient_id=?",
                Integer.class, emergency.getId())).isEqualTo(1);
    }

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
        assertThat(mobileResults.content()).extracting(row -> row.mobileNumber()).containsExactly("9876543210");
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
        return serviceFor(organizationId, branchId, null);
    }

    private PatientService serviceFor(UUID organizationId, UUID branchId, UUID actorId) {
        AuthorizationService authorizationService = mock(AuthorizationService.class);
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(true);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(authorizationService.currentUserId()).thenReturn(actorId);
        return new PatientService(
                patientRepository,
                contactRepository,
                mock(NumberingService.class),
                authorizationService,
                mock(AuditService.class),
                genderMasterRepository,
                bloodGroupMasterRepository,
                mock(com.hms.common.idempotency.IdempotencyService.class),
                jdbcTemplate);
    }

    private void ensureScope(UUID organizationId, UUID branchId) {
        jdbcTemplate.update(
                "insert into organizations(id,name,code,slug,email,timezone,currency_code,status,created_at,updated_at) "
                        + "values (?, 'Emergency Test Hospital', ?, ?, ?, 'UTC','INR','ACTIVE',now(),now()) "
                        + "on conflict (id) do nothing",
                organizationId, organizationId.toString(), organizationId.toString().replace("-", ""),
                organizationId + "@example.test");
        jdbcTemplate.update(
                "insert into branches(id,organization_id,name,code,timezone,status,created_at,updated_at) "
                        + "values (?, ?, 'Emergency Test Branch', ?, 'Asia/Kolkata','ACTIVE',now(),now()) "
                        + "on conflict (id) do nothing",
                branchId, organizationId, branchId.toString());
    }

    private void ensureActor(UUID organizationId, UUID actorId) {
        jdbcTemplate.update(
                "insert into users(id,organization_id,first_name,last_name,email,account_status,status,created_at,updated_at) "
                        + "values (?, ?, 'Audit','Actor',?,'ACTIVE','ACTIVE',now(),now()) "
                        + "on conflict (id) do nothing",
                actorId, organizationId, actorId + "@audit.test");
    }
}
