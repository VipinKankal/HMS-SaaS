package com.hms.modules.ipdpackage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.common.code.ServiceCodeService;
import com.hms.common.exception.ConflictException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.ipdpackage.dto.IpdPackageCategoryRequest;
import com.hms.modules.ipdpackage.dto.IpdPackageCategoryStatusRequest;
import com.hms.modules.ipdpackage.entity.IpdPackageCategory;
import com.hms.modules.ipdpackage.repository.IpdPackageCategoryRepository;
import com.hms.modules.ipdpackage.service.IpdPackageCategoryServiceImpl;
import com.hms.security.AuthorizationService;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class IpdPackageCategoryServiceTest {
    @Mock
    private IpdPackageCategoryRepository repository;
    @Mock
    private AuthorizationService authorization;
    @Mock
    private AuditService audit;
    @Mock
    private ServiceCodeService serviceCodes;

    private IpdPackageCategoryServiceImpl service;
    private UUID organizationId;
    private UUID branchId;
    private UUID userId;

    @BeforeEach
    void setUp() {
        service = new IpdPackageCategoryServiceImpl(repository, authorization, audit, serviceCodes);
        organizationId = UUID.randomUUID();
        branchId = UUID.randomUUID();
        userId = UUID.randomUUID();
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(authorization.requireBranchId()).thenReturn(branchId);
    }

    @Test
    void createAssignsBranchScopeAndGeneratedCode() {
        UUID categoryId = UUID.randomUUID();
        when(repository.existsByOrganizationIdAndBranchIdAndNameIgnoreCaseAndDeletedAtIsNull(
                organizationId, branchId, "Surgical")).thenReturn(false);
        when(serviceCodes.next("IPC")).thenReturn("IPC001");
        when(authorization.currentUserId()).thenReturn(userId);
        when(repository.save(any(IpdPackageCategory.class))).thenAnswer(invocation -> {
            IpdPackageCategory category = invocation.getArgument(0);
            category.setId(categoryId);
            return category;
        });

        var result = service.create(new IpdPackageCategoryRequest(" Surgical ", " surgery ", null));

        assertThat(result).satisfies(category -> {
            assertThat(category.id()).isEqualTo(categoryId);
            assertThat(category.organizationId()).isEqualTo(organizationId);
            assertThat(category.branchId()).isEqualTo(branchId);
            assertThat(category.code()).isEqualTo("IPC001");
            assertThat(category.name()).isEqualTo("Surgical");
            assertThat(category.description()).isEqualTo("surgery");
            assertThat(category.status()).isEqualTo("ACTIVE");
        });
        verify(authorization).requireRole("HOSPITAL_ADMIN");
        verify(audit).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void duplicateNamesAreRejectedWithinTheCurrentBranch() {
        when(repository.existsByOrganizationIdAndBranchIdAndNameIgnoreCaseAndDeletedAtIsNull(
                organizationId, branchId, "Surgical")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new IpdPackageCategoryRequest("Surgical", null, null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    void deleteArchivesCategoryWithoutRemovingItsIdentity() {
        UUID id = UUID.randomUUID();
        IpdPackageCategory category = new IpdPackageCategory();
        category.setId(id);
        category.setOrganizationId(organizationId);
        category.setBranchId(branchId);
        category.setCode("IPC001");
        category.setName("Surgical");
        category.setStatus("ACTIVE");
        category.setCreatedAt(Instant.now());
        category.setUpdatedAt(Instant.now());
        when(repository.findByIdAndOrganizationIdAndBranchIdAndDeletedAtIsNull(
                id, organizationId, branchId)).thenReturn(Optional.of(category));
        when(repository.save(category)).thenReturn(category);

        var result = service.delete(id);

        assertThat(result.status()).isEqualTo("INACTIVE");
        assertThat(category.getDeletedAt()).isNotNull();
        verify(authorization).requireRole("HOSPITAL_ADMIN");
    }

    @Test
    void invalidStatusIsRejected() {
        UUID id = UUID.randomUUID();
        IpdPackageCategory category = new IpdPackageCategory();
        category.setId(id);
        category.setOrganizationId(organizationId);
        category.setBranchId(branchId);
        when(repository.findByIdAndOrganizationIdAndBranchIdAndDeletedAtIsNull(
                id, organizationId, branchId)).thenReturn(Optional.of(category));

        assertThatThrownBy(() -> service.changeStatus(id, new IpdPackageCategoryStatusRequest("DRAFT")))
                .hasMessageContaining("Status must be ACTIVE or INACTIVE");
    }
}
