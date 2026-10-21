package com.hms.modules.audit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

import com.hms.modules.audit.service.AuditQueryService;
import com.hms.modules.audit.service.AuditService;
import com.hms.security.AuthenticatedUser;
import com.hms.security.HmsAuthenticationToken;
import com.hms.testing.PostgresTestDatabase;
@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=validate", "logging.level.root=WARN"})
@EnabledIf("databaseAvailable")
class AuditIntegrationTests {
    static boolean databaseAvailable() { return PostgresTestDatabase.available(); }
    @DynamicPropertySource static void database(DynamicPropertyRegistry properties) { PostgresTestDatabase.configure(properties); }
    @Autowired JdbcTemplate jdbc;
    @Autowired AuditService service;
    @Autowired AuditQueryService queries;
    @Autowired PlatformTransactionManager transactions;
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    @Test void auditCommitsWithBusinessTransactionAndRedactsNestedSecrets() {
        UUID entity = UUID.randomUUID();
        TransactionTemplate tx = new TransactionTemplate(transactions);
        tx.executeWithoutResult(status -> service.record(AuditService.AuditEntry.of("TEST", "UPDATE", "Test", entity)
                .withSnapshot(null, Map.of("name", "preserved", "nested", List.of(Map.of("password", "never-store-this", "refreshToken", "never-store-token"))))));
        String values = jdbc.queryForObject("SELECT new_values::text FROM audit_logs WHERE entity_id = ?", String.class, entity);
        assertThat(values).contains("preserved", "[REDACTED]").doesNotContain("never-store-this", "never-store-token");
        UUID rolledBack = UUID.randomUUID();
        assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
            service.record(AuditService.AuditEntry.of("TEST", "UPDATE", "Test", rolledBack));
            throw new IllegalStateException("Business operation failed");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE entity_id = ?", Integer.class, rolledBack)).isZero();
    }

    @Test void auditRowsCannotBeUpdatedDeletedOrTruncated() {
        UUID entity = UUID.randomUUID();
        service.record(AuditService.AuditEntry.of("TEST", "CREATE", "Test", entity));
        assertThatThrownBy(() -> jdbc.update("UPDATE audit_logs SET action = 'OTHER' WHERE entity_id = ?", entity))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM audit_logs WHERE entity_id = ?", entity))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> {
            try { jdbc.execute("TRUNCATE audit_logs"); } finally { status.setRollbackOnly(); }
        })).isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE entity_id = ?", Integer.class, entity)).isEqualTo(1);
    }

    @Test void auditQueryUsesTrustedTenantBranchAndPermissionAndCapsPagination() {
        UUID org = UUID.randomUUID(), branch = UUID.randomUUID(), user = UUID.randomUUID();
        UUID visible = UUID.randomUUID(), hidden = UUID.randomUUID();
        authenticate(org, branch, user, Set.of("AUDIT_VIEW"));
        service.record(AuditService.AuditEntry.of("TEST", "CREATE", "Test", visible));
        authenticate(UUID.randomUUID(), UUID.randomUUID(), user, Set.of("AUDIT_VIEW"));
        service.record(AuditService.AuditEntry.of("TEST", "CREATE", "Test", hidden));
        authenticate(org, branch, user, Set.of("AUDIT_VIEW"));
        assertThat(queries.list(0, 1000).content()).extracting(value -> value.entityId()).containsExactly(visible);
        assertThat(queries.list(0, 1000).size()).isEqualTo(100);
        authenticate(org, branch, user, Set.of());
        assertThatThrownBy(() -> queries.list(0, 20)).isInstanceOf(com.hms.common.exception.AuthorizationException.class);
    }

    private void authenticate(UUID org, UUID branch, UUID user, Set<String> permissions) {
        SecurityContextHolder.getContext().setAuthentication(new HmsAuthenticationToken(
                new AuthenticatedUser(user, UUID.randomUUID(), org, branch, Set.of("DOCTOR"), permissions, 0), List.of(), null));
    }
}
