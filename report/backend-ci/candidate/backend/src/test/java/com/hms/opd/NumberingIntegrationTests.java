package com.hms.modules.opd;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import static org.assertj.core.api.Assertions.*;

import com.hms.modules.opd.service.NumberingService;
import com.hms.testing.PostgresTestDatabase;
@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=validate", "logging.level.root=WARN"})
@EnabledIf("databaseAvailable")
class NumberingIntegrationTests {
    static boolean databaseAvailable() { return PostgresTestDatabase.available(); }
    @DynamicPropertySource static void database(DynamicPropertyRegistry properties) { PostgresTestDatabase.configure(properties); }
    @Autowired NumberingService service;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactions;

    @Test void simultaneousFirstUseAllocatesUniqueNumbersFromOneNamespace() throws Exception {
        UUID organization = UUID.randomUUID(), branch = UUID.randomUUID();
        var results = new HashSet<String>();
        try (var pool = Executors.newFixedThreadPool(8)) {
            var futures = new ArrayList<Future<String>>();
            for (int i = 0; i < 32; i++) futures.add(pool.submit(() -> service.next("CONCURRENT_TEST", organization, branch, "T-")));
            for (var result : futures) results.add(result.get(20, TimeUnit.SECONDS));
        }
        assertThat(results).hasSize(32).contains("T-000001", "T-000032");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM numbering_sequences WHERE organization_id = ? AND branch_id = ?", Integer.class, organization, branch)).isEqualTo(1);
    }

    @Test void nullBranchIsAnExactOrganizationNamespaceAndNeverSelectsAnotherBranch() {
        UUID org = UUID.randomUUID(), branch = UUID.randomUUID();
        String type = "SCOPE_" + UUID.randomUUID();
        assertThat(service.next(type, org, branch, "B-")).isEqualTo("B-000001");
        assertThat(service.next(type, org, null, "O-")).isEqualTo("O-000001");
        assertThat(service.next(type, null, null, "G-")).isEqualTo("G-000001");
        assertThat(service.next(type, org, null, "O-")).isEqualTo("O-000002");
    }

    @Test void rollbackDoesNotReuseAllocatedNumberAndDatabaseRejectsDuplicateNamespace() {
        UUID org = UUID.randomUUID();
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            assertThat(service.next("ROLLBACK_TEST", org, null, "R-")).isEqualTo("R-000001");
            status.setRollbackOnly();
        });
        assertThat(service.next("ROLLBACK_TEST", org, null, "R-")).isEqualTo("R-000002");
        assertThatThrownBy(() -> jdbc.update("INSERT INTO numbering_sequences (id, organization_id, sequence_type, current_value) VALUES (?, ?, 'ROLLBACK_TEST', 0)", UUID.randomUUID(), org))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }
}
