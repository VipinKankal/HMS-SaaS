package com.hms.modules.opd;

import com.hms.modules.opd.entity.OpdVisit;
import com.hms.modules.opd.repository.OpdVisitRepository;
import com.hms.modules.opd.repository.OpdVisitSpecifications;
import com.hms.testing.PostgresTestDatabase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=none", "logging.level.root=WARN"})
@EnabledIf("databaseAvailable")
class OpdVisitRepositoryIntegrationTest {

    static boolean databaseAvailable() {
        return PostgresTestDatabase.available();
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        PostgresTestDatabase.configure(properties);
    }

    @Autowired
    private OpdVisitRepository repository;

    @Test
    void ownerStatusCountSupportsRequiredStartTimestamp() {
        UUID organizationId = UUID.randomUUID();
        UUID doctorId = UUID.randomUUID();
        Instant start = Instant.now();
        Instant end = start.plusSeconds(60);

        assertThat(repository.countStatusForOwner(organizationId, null, start, end)).isEmpty();
        assertThat(repository.countForOwner(
                organizationId, null, doctorId, "COMPLETED", start, end)).isZero();
        assertThat(repository.countForOwnerAndStatuses(
                organizationId, null, doctorId, List.of("WAITING"), start)).isZero();
    }

    @Test
    void searchOmitsNullFiltersAndAppliesEveryProvidedFilter() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID otherBranchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID otherPatientId = UUID.randomUUID();
        UUID doctorId = UUID.randomUUID();
        UUID otherDoctorId = UUID.randomUUID();
        Instant from = Instant.parse("2026-04-27T00:00:00Z");
        Instant to = Instant.parse("2026-04-30T00:00:00Z");

        List<OpdVisit> visits = List.of(
                visit(organizationId, branchId, patientId, doctorId, "WAITING",
                        Instant.parse("2026-04-28T00:00:00Z")),
                visit(organizationId, branchId, otherPatientId, doctorId, "COMPLETED",
                        Instant.parse("2026-04-26T00:00:00Z")),
                visit(organizationId, branchId, patientId, otherDoctorId, "COMPLETED",
                        Instant.parse("2026-04-29T00:00:00Z")),
                visit(organizationId, branchId, patientId, doctorId, "COMPLETED",
                        Instant.parse("2026-04-29T00:00:00Z")),
                visit(organizationId, branchId, patientId, doctorId, "COMPLETED", to),
                visit(organizationId, otherBranchId, patientId, doctorId, "COMPLETED",
                        Instant.parse("2026-04-29T00:00:00Z")));
        repository.saveAllAndFlush(visits);
        try {
            var noOptionalFilters = repository.findAll(
                    OpdVisitSpecifications.search(organizationId, branchId, null, null,
                            null, null, null),
                    PageRequest.of(0, 20));
            assertThat(noOptionalFilters.getContent().stream().map(visit -> visit.getId()).toList())
                    .containsExactlyInAnyOrderElementsOf(visits.subList(0, 5).stream()
                            .map(visit -> visit.getId()).toList());

            var allFilters = repository.findAll(
                    OpdVisitSpecifications.search(organizationId, branchId, patientId, doctorId,
                            "COMPLETED", from, to),
                    PageRequest.of(0, 20));
            assertThat(allFilters.getContent().stream().map(visit -> visit.getId()).toList())
                    .containsExactly(visits.get(3).getId());
        } finally {
            repository.deleteAll(visits);
        }
    }

    private static OpdVisit visit(UUID organizationId, UUID branchId, UUID patientId, UUID doctorId,
            String status, Instant createdAt) {
        OpdVisit visit = new OpdVisit();
        visit.setId(UUID.randomUUID());
        visit.setOrganizationId(organizationId);
        visit.setBranchId(branchId);
        visit.setPatientId(patientId);
        visit.setDoctorId(doctorId);
        visit.setStatus(status);
        visit.setCreatedAt(createdAt);
        return visit;
    }
}
