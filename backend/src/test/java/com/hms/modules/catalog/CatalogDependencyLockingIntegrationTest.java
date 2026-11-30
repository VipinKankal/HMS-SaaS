package com.hms.modules.catalog;

import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.ipdpackage.dto.IpdPackageCategoryStatusRequest;
import com.hms.modules.ipdpackage.repository.IpdPackageCategoryRepository;
import com.hms.modules.ipdpackage.service.IpdPackageCategoryServiceImpl;
import com.hms.modules.ipdpackage.service.IpdPackageService;
import com.hms.modules.ipdpackage.dto.IpdPackageRequest;
import com.hms.modules.laboratory.controller.LabTestCategoryController;
import com.hms.modules.laboratory.dto.request.LabTestMasterRequest;
import com.hms.modules.laboratory.service.LabTestMasterService;
import com.hms.modules.laboratory.service.SampleTypeService;
import com.hms.modules.radiology.dto.request.RadiologyProcedureRequest;
import com.hms.modules.radiology.service.RadiologyModalityService;
import com.hms.modules.radiology.service.RadiologyProcedureCategoryService;
import com.hms.modules.radiology.service.RadiologyProcedureService;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "logging.level.root=WARN",
        "debug=false",
        "hms.bootstrap.super-admin.enabled=false"
})
@EnabledIf("databaseAvailable")
class CatalogDependencyLockingIntegrationTest {

    static boolean databaseAvailable() {
        return PostgresTestDatabase.available();
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        PostgresTestDatabase.configure(registry);
    }

    @Autowired private JdbcTemplate jdbc;
    @Autowired private LabTestMasterService labTests;
    @Autowired private SampleTypeService sampleTypes;
    @Autowired private LabTestCategoryController labCategories;
    @Autowired private RadiologyProcedureService radiologyProcedures;
    @Autowired private RadiologyProcedureCategoryService radiologyCategories;
    @Autowired private RadiologyModalityService modalities;
    @Autowired private IpdPackageCategoryServiceImpl ipdCategories;
    @Autowired private IpdPackageService ipdPackages;
    @Autowired private IpdPackageCategoryRepository ipdCategoryRepository;
    @MockitoSpyBean private AuditService audit;

    private UUID organizationId;
    private UUID branchId;
    private UUID userId;
    private UUID otherOrganizationId;
    private UUID otherBranchId;
    private UUID otherUserId;
    private UUID labCategoryId;
    private UUID sampleTypeId;
    private UUID radiologyCategoryId;
    private UUID modalityId;
    private UUID ipdCategoryId;
    private UUID departmentId;

    @BeforeEach
    void setUp() {
        organizationId = UUID.randomUUID();
        branchId = UUID.randomUUID();
        userId = UUID.randomUUID();
        otherOrganizationId = UUID.randomUUID();
        otherBranchId = UUID.randomUUID();
        otherUserId = UUID.randomUUID();
        labCategoryId = UUID.randomUUID();
        sampleTypeId = UUID.randomUUID();
        radiologyCategoryId = UUID.randomUUID();
        modalityId = UUID.randomUUID();
        ipdCategoryId = UUID.randomUUID();
        departmentId = UUID.randomUUID();

        insertOrganization(organizationId);
        insertBranch(branchId, organizationId);
        insertUser(userId, organizationId);
        insertOrganization(otherOrganizationId);
        insertBranch(otherBranchId, otherOrganizationId);
        insertUser(otherUserId, otherOrganizationId);

        jdbc.update("""
                insert into lab_test_categories
                    (id, organization_id, code, name, status, created_by, created_at, updated_at)
                values (?, ?, ?, 'Hematology', 'ACTIVE', ?, now(), now())
                """, labCategoryId, organizationId, "LC-" + labCategoryId, userId);
        jdbc.update("""
                insert into sample_types
                    (id, organization_id, name, code, status, created_at, updated_at)
                values (?, ?, 'Blood', ?, 'ACTIVE', now(), now())
                """, sampleTypeId, organizationId, "LS-" + sampleTypeId);
        jdbc.update("""
                insert into radiology_procedure_categories
                    (id, organization_id, name, code, status, created_at, updated_at)
                values (?, ?, 'Imaging', ?, 'ACTIVE', now(), now())
                """, radiologyCategoryId, organizationId, "RC-" + radiologyCategoryId);
        jdbc.update("""
                insert into radiology_modalities
                    (id, organization_id, branch_id, name, code, status, created_at, updated_at)
                values (?, ?, ?, 'X-Ray', ?, 'ACTIVE', now(), now())
                """, modalityId, organizationId, branchId, "RM-" + modalityId);
        jdbc.update("""
                insert into ipd_package_categories
                    (id, organization_id, branch_id, code, name, status, created_by, created_at, updated_at)
                values (?, ?, ?, ?, 'Surgical', 'ACTIVE', ?, now(), now())
                """, ipdCategoryId, organizationId, branchId, "IPC-" + ipdCategoryId, userId);
        jdbc.update("""
                insert into departments
                    (id, organization_id, branch_id, name, code, status, created_at, updated_at)
                values (?, ?, ?, 'General', ?, 'ACTIVE', now(), now())
                """, departmentId, organizationId, branchId, "D-" + departmentId);

        authenticate(organizationId, branchId, userId);
    }

    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();
        jdbc.update("delete from ipd_package_version_services where package_version_id in "
                + "(select id from ipd_package_versions where package_id in "
                + "(select id from ipd_packages where organization_id = ?))", organizationId);
        jdbc.update("delete from lab_test_masters where organization_id = ?", organizationId);
        jdbc.update("delete from radiology_procedures where organization_id = ?", organizationId);
        jdbc.update("delete from ipd_package_versions where package_id in "
                + "(select id from ipd_packages where organization_id = ?)", organizationId);
        jdbc.update("delete from ipd_packages where organization_id = ?", organizationId);
        jdbc.update("delete from lab_test_categories where id = ?", labCategoryId);
        jdbc.update("delete from sample_types where id = ?", sampleTypeId);
        jdbc.update("delete from radiology_procedure_categories where id = ?", radiologyCategoryId);
        jdbc.update("delete from radiology_modalities where id = ?", modalityId);
        jdbc.update("delete from ipd_package_categories where id = ?", ipdCategoryId);
        jdbc.update("delete from departments where id = ?", departmentId);
    }

    @Test
    void activeLabReferencesBlockCategoryAndSampleTypeArchive() {
        labTests.create(labTestRequest(labCategoryId, sampleTypeId));

        assertThatThrownBy(() -> labCategories.changeStatus(
                labCategoryId,
                new LabTestCategoryController.LabTestCategoryStatusRequest("ARCHIVED", "Retired"),
                null))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("laboratory tests");
        assertThatThrownBy(() -> sampleTypes.delete(sampleTypeId, "Retired"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("laboratory tests");
    }

    @Test
    void activeRadiologyReferencesBlockCategoryAndModalityArchive() {
        radiologyProcedures.create(radiologyRequest(radiologyCategoryId, modalityId));

        assertThatThrownBy(() -> radiologyCategories.delete(radiologyCategoryId, "Retired"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("radiology services");
        assertThatThrownBy(() -> modalities.delete(modalityId, "Retired"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("radiology services");
    }

    @Test
    void currentIpdPackageReferenceBlocksCategoryStatusAndArchiveAndIsBranchScoped() {
        UUID procedureId = createRadiologyProcedure();
        createIpdPackage(procedureId);

        assertThat(ipdCategoryRepository.hasActivePackages(ipdCategoryId, organizationId, branchId)).isTrue();
        assertThat(ipdCategoryRepository.hasPackages(ipdCategoryId, otherOrganizationId, otherBranchId)).isFalse();
        assertThat(ipdCategoryRepository.hasPackages(ipdCategoryId, organizationId, otherBranchId)).isFalse();
        assertThatThrownBy(() -> ipdCategories.changeStatus(
                ipdCategoryId, new IpdPackageCategoryStatusRequest("INACTIVE", "Retired")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("IPD packages");
        assertThatThrownBy(() -> ipdCategories.delete(ipdCategoryId, "Retired"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("IPD packages");
    }

    @Test
    void radiologyProcedureCreationLocksItsCategoryAndModalityUntilCommit() throws Exception {
        CountDownLatch createAuditReached = new CountDownLatch(1);
        CountDownLatch releaseCreate = new CountDownLatch(1);
        pauseAuditFor("RADIOLOGY_PROCEDURE_CREATE", createAuditReached, releaseCreate);

        ExecutorService workers = Executors.newFixedThreadPool(3);
        try {
            Future<?> creation = workers.submit(authenticated(() ->
                    radiologyProcedures.create(radiologyRequest(radiologyCategoryId, modalityId))));
            assertThat(createAuditReached.await(10, TimeUnit.SECONDS)).isTrue();

            CountDownLatch categoryStarted = new CountDownLatch(1);
            CountDownLatch modalityStarted = new CountDownLatch(1);
            Future<?> categoryArchive = workers.submit(authenticated(() -> {
                categoryStarted.countDown();
                return radiologyCategories.delete(radiologyCategoryId, "Retired");
            }));
            Future<?> modalityArchive = workers.submit(authenticated(() -> {
                modalityStarted.countDown();
                return modalities.delete(modalityId, "Retired");
            }));
            assertThat(categoryStarted.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(modalityStarted.await(5, TimeUnit.SECONDS)).isTrue();
            assertFutureRemainsBlocked(categoryArchive);
            assertFutureRemainsBlocked(modalityArchive);

            releaseCreate.countDown();
            creation.get(30, TimeUnit.SECONDS);
            assertConflict(categoryArchive);
            assertConflict(modalityArchive);
        } finally {
            releaseCreate.countDown();
            workers.shutdownNow();
        }
    }

    @Test
    void ipdPackageCreationLocksItsCategoryUntilCommit() throws Exception {
        UUID procedureId = createRadiologyProcedure();
        CountDownLatch createAuditReached = new CountDownLatch(1);
        CountDownLatch releaseCreate = new CountDownLatch(1);
        pauseAuditFor("IPD_PACKAGE_CREATED", createAuditReached, releaseCreate);

        ExecutorService workers = Executors.newFixedThreadPool(3);
        try {
            Future<?> creation = workers.submit(authenticated(() -> createIpdPackage(procedureId)));
            assertThat(createAuditReached.await(10, TimeUnit.SECONDS)).isTrue();

            CountDownLatch archiveStarted = new CountDownLatch(1);
            Future<?> archive = workers.submit(authenticated(() -> {
                archiveStarted.countDown();
                return ipdCategories.delete(ipdCategoryId, "Retired");
            }));
            assertThat(archiveStarted.await(5, TimeUnit.SECONDS)).isTrue();
            assertFutureRemainsBlocked(archive);

            releaseCreate.countDown();
            creation.get(30, TimeUnit.SECONDS);
            assertConflict(archive);
        } finally {
            releaseCreate.countDown();
            workers.shutdownNow();
        }
    }

    @Test
    void dependentCreationRejectsCatalogRowsFromAnotherTenant() {
        authenticate(otherOrganizationId, otherBranchId, otherUserId);

        assertThatThrownBy(() -> labTests.create(labTestRequest(labCategoryId, null)))
                .isInstanceOf(BusinessValidationException.class);
        assertThatThrownBy(() -> labTests.create(labTestRequest(null, sampleTypeId)))
                .isInstanceOf(BusinessValidationException.class);
        assertThatThrownBy(() -> radiologyProcedures.create(radiologyRequest(radiologyCategoryId, null)))
                .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
        assertThatThrownBy(() -> radiologyProcedures.create(radiologyRequest(null, modalityId)))
                .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
    }

    @Test
    void labTestCreationLocksCategoryUntilItsReferenceIsCommitted() throws Exception {
        CountDownLatch createAuditReached = new CountDownLatch(1);
        CountDownLatch releaseCreate = new CountDownLatch(1);
        pauseAuditFor("LAB_TEST_MASTER_CREATE", createAuditReached, releaseCreate);

        ExecutorService workers = Executors.newFixedThreadPool(3);
        try {
            Future<?> creation = workers.submit(authenticated(() ->
                    labTests.create(labTestRequest(labCategoryId, sampleTypeId))));
            assertThat(createAuditReached.await(10, TimeUnit.SECONDS)).isTrue();

            CountDownLatch archiveStarted = new CountDownLatch(1);
            Future<?> archive = workers.submit(authenticated(() -> {
                archiveStarted.countDown();
                return labCategories.changeStatus(labCategoryId,
                        new LabTestCategoryController.LabTestCategoryStatusRequest("ARCHIVED", "Retired"), null);
            }));
            CountDownLatch sampleArchiveStarted = new CountDownLatch(1);
            Future<?> sampleArchive = workers.submit(authenticated(() -> {
                sampleArchiveStarted.countDown();
                return sampleTypes.delete(sampleTypeId, "Retired");
            }));
            assertThat(archiveStarted.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(sampleArchiveStarted.await(5, TimeUnit.SECONDS)).isTrue();
            assertFutureRemainsBlocked(archive);
            assertFutureRemainsBlocked(sampleArchive);

            releaseCreate.countDown();
            creation.get(30, TimeUnit.SECONDS);
            assertConflict(archive);
            assertConflict(sampleArchive);
        } finally {
            releaseCreate.countDown();
            workers.shutdownNow();
        }
    }

    @Test
    void categoryArchiveLocksOutConcurrentLabTestCreation() throws Exception {
        CountDownLatch archiveAuditReached = new CountDownLatch(1);
        CountDownLatch releaseArchive = new CountDownLatch(1);
        pauseAuditFor("LAB_TEST_CATEGORY_STATUS_CHANGED", archiveAuditReached, releaseArchive);

        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            Future<?> archive = workers.submit(authenticated(() ->
                    labCategories.changeStatus(labCategoryId,
                            new LabTestCategoryController.LabTestCategoryStatusRequest("ARCHIVED", "Retired"), null)));
            assertThat(archiveAuditReached.await(10, TimeUnit.SECONDS)).isTrue();

            CountDownLatch createStarted = new CountDownLatch(1);
            Future<?> creation = workers.submit(authenticated(() -> {
                createStarted.countDown();
                return labTests.create(labTestRequest(labCategoryId, null));
            }));
            assertThat(createStarted.await(5, TimeUnit.SECONDS)).isTrue();
            assertFutureRemainsBlocked(creation);

            releaseArchive.countDown();
            archive.get(30, TimeUnit.SECONDS);
            ExecutionException failure = assertThrows(
                    ExecutionException.class, () -> creation.get(30, TimeUnit.SECONDS));
            assertThat(failure.getCause()).isInstanceOf(BusinessValidationException.class);
        } finally {
            releaseArchive.countDown();
            workers.shutdownNow();
        }
    }

    private void pauseAuditFor(String action, CountDownLatch reached, CountDownLatch release) {
        doAnswer(invocation -> {
            AuditService.AuditEntry entry = invocation.getArgument(0);
            if (action.equals(entry.action())) {
                reached.countDown();
                if (!release.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Timed out waiting to release the integration-test transaction");
                }
            }
            return invocation.callRealMethod();
        }).when(audit).record(any(AuditService.AuditEntry.class));
    }

    private static void assertFutureRemainsBlocked(Future<?> future) throws Exception {
        assertThatThrownBy(() -> future.get(300, TimeUnit.MILLISECONDS))
                .isInstanceOf(TimeoutException.class);
    }

    private static void assertConflict(Future<?> future) throws Exception {
        ExecutionException failure = assertThrows(
                ExecutionException.class, () -> future.get(30, TimeUnit.SECONDS));
        assertThat(failure.getCause()).isInstanceOf(ConflictException.class);
    }

    private Runnable authenticated(Runnable operation) {
        return () -> {
            authenticate(organizationId, branchId, userId);
            try {
                operation.run();
            } finally {
                SecurityContextHolder.clearContext();
            }
        };
    }

    private <T> java.util.concurrent.Callable<T> authenticated(java.util.concurrent.Callable<T> operation) {
        return () -> {
            authenticate(organizationId, branchId, userId);
            try {
                return operation.call();
            } finally {
                SecurityContextHolder.clearContext();
            }
        };
    }

    private static LabTestMasterRequest labTestRequest(UUID category, UUID sampleType) {
        return new LabTestMasterRequest(
                "Concurrent Test", null, null, sampleType, null, null, "ACTIVE", category, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null);
    }

    private static RadiologyProcedureRequest radiologyRequest(UUID category, UUID modality) {
        return new RadiologyProcedureRequest(
                "Concurrent Imaging", null, category, modality, null, null, null, null, null,
                null, null, null, null, null, null, null, null, "ACTIVE");
    }

    private UUID createRadiologyProcedure() {
        return radiologyProcedures.create(radiologyRequest(radiologyCategoryId, modalityId)).id();
    }

    private void createIpdPackage(UUID procedureId) {
        ipdPackages.create(new IpdPackageRequest(
                "Surgical package", null, "Surgical", departmentId, "Description", "GENERAL",
                null, 1, "ADMISSION", null, null, null, null, null,
                List.of(new IpdPackageRequest.IncludedService("RADIOLOGY", procedureId, 1, null)),
                "ACTIVE"));
    }

    private void authenticate(UUID organization, UUID branch, UUID user) {
        SecurityContextHolder.getContext().setAuthentication(new HmsAuthenticationToken(
                new AuthenticatedUser(user, organization, branch, Set.of("HOSPITAL_ADMIN"), Set.of(), 0),
                List.of(), null));
    }

    private void insertOrganization(UUID id) {
        jdbc.update("""
                insert into organizations
                    (id, name, code, slug, email, timezone, currency_code, status, created_at, updated_at)
                values (?, 'Catalog Test', ?, ?, ?, 'UTC', 'INR', 'ACTIVE', now(), now())
                """, id, id.toString(), id.toString().replace("-", ""), id + "@catalog.test");
    }

    private void insertBranch(UUID id, UUID organization) {
        jdbc.update("""
                insert into branches
                    (id, organization_id, name, code, timezone, status, created_at, updated_at)
                values (?, ?, 'Catalog Test Branch', ?, 'UTC', 'ACTIVE', now(), now())
                """, id, organization, id.toString());
    }

    private void insertUser(UUID id, UUID organization) {
        jdbc.update("""
                insert into users
                    (id, organization_id, first_name, last_name, email, account_status,
                     status, created_at, updated_at)
                values (?, ?, 'Catalog', 'Tester', ?, 'ACTIVE', 'ACTIVE', now(), now())
                """, id, organization, id + "@catalog.test");
    }
}
