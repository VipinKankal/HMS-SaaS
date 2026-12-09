package com.hms.modules.opd;

import com.hms.modules.opd.repository.OpdVisitRepository;
import com.hms.testing.PostgresTestDatabase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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
}
