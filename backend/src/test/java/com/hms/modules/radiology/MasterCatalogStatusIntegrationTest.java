package com.hms.modules.radiology;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.ipdpackage.repository.IpdPackageCategoryRepository;
import com.hms.modules.radiology.service.RadiologyModalityService;
import com.hms.security.AuthenticatedUser;
import com.hms.security.HmsAuthenticationToken;
import com.hms.testing.PostgresTestDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "logging.level.root=WARN",
        "debug=false",
        "hms.bootstrap.super-admin.enabled=false"
})
@EnabledIf("databaseAvailable")
class MasterCatalogStatusIntegrationTest {

    static boolean databaseAvailable() {
        return PostgresTestDatabase.available();
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        PostgresTestDatabase.configure(registry);
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private RadiologyModalityService service;

    @Autowired
    private IpdPackageCategoryRepository packageCategories;

    @MockitoSpyBean
    private AuditService auditService;

    private UUID organizationId;
    private UUID branchId;
    private UUID modalityId;

    @BeforeEach
    void setUp() {
        organizationId = UUID.randomUUID();
        branchId = UUID.randomUUID();
        modalityId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        jdbc.update("""
                insert into radiology_modalities
                    (id, organization_id, branch_id, name, code, status, created_at, updated_at)
                values (?, ?, ?, 'X-Ray', ?, 'ACTIVE', now(), now())
                """, modalityId, organizationId, branchId, modalityId.toString());
        SecurityContextHolder.getContext().setAuthentication(new HmsAuthenticationToken(
                new AuthenticatedUser(userId, organizationId, branchId,
                        Set.of("HOSPITAL_ADMIN"), Set.of(), 0),
                List.of(), null));
    }

    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();
        jdbc.update("delete from radiology_modalities where id = ?", modalityId);
    }

    @Test
    void archiveKeepsTheMasterRowAndCommitsItsAuditEvent() {
        service.delete(modalityId, "Modality retired");

        assertThat(jdbc.queryForObject(
                "select status from radiology_modalities where id = ?", String.class, modalityId))
                .isEqualTo("INACTIVE");
        assertThat(jdbc.queryForObject(
                "select deleted_at is not null from radiology_modalities where id = ?", Boolean.class, modalityId))
                .isTrue();
        assertThat(jdbc.queryForObject(
                "select count(*) from audit_logs where entity_id = ? and action = ?",
                Integer.class, modalityId, "RADIOLOGY_MODALITY_STATUS_CHANGED"))
                .isEqualTo(1);
    }

    @Test
    void inactivateChecksActiveRadiologyServiceReferences() {
        service.changeStatus(modalityId, "INACTIVE", "Temporarily unavailable");

        assertThat(jdbc.queryForObject(
                "select status from radiology_modalities where id = ?", String.class, modalityId))
                .isEqualTo("INACTIVE");
        assertThat(jdbc.queryForObject(
                "select deleted_at is not null from radiology_modalities where id = ?", Boolean.class, modalityId))
                .isFalse();
    }

    @Test
    void archiveRollsBackWhenItsAuditEventCannotBeWritten() {
        doThrow(new IllegalStateException("Audit write failed"))
                .when(auditService).record(any(AuditService.AuditEntry.class));

        assertThatThrownBy(() -> service.delete(modalityId, "Modality retired"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Audit write failed");

        assertThat(jdbc.queryForObject(
                "select status from radiology_modalities where id = ?", String.class, modalityId))
                .isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject(
                "select deleted_at is not null from radiology_modalities where id = ?", Boolean.class, modalityId))
                .isFalse();
        assertThat(jdbc.queryForObject(
                "select count(*) from audit_logs where entity_id = ? and action = ?",
                Integer.class, modalityId, "RADIOLOGY_MODALITY_STATUS_CHANGED"))
                .isZero();
    }

    @Test
    void packageCategoryDependencyQueriesRunAgainstTheMigratedSchema() {
        UUID categoryId = UUID.randomUUID();

        assertThat(packageCategories.hasActivePackages(categoryId, organizationId, branchId)).isFalse();
        assertThat(packageCategories.hasPackages(categoryId, organizationId, branchId)).isFalse();
    }
}
