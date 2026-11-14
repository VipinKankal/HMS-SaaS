package com.hms.modules.branch;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.branch.dto.request.BranchRequest;
import com.hms.modules.branch.dto.request.BranchStatusRequest;
import com.hms.modules.branch.dto.response.BranchResponse;
import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.modules.branch.repository.BranchSettingRepository;
import com.hms.modules.branch.service.BranchService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
@ExtendWith(MockitoExtension.class)
class BranchServiceTest {
    @Mock private com.hms.security.TenantAdministrationAccessService access;
    @Mock private com.hms.common.code.DisplayCodeService displayCodes;

    @Mock
    private BranchRepository repository;

    @Mock
    private OrganizationRepository organizationRepository;

    @Mock
    private BranchSettingRepository branchSettingRepository;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private BranchService service;

    private static BranchRequest request(UUID organizationId) {
        return new BranchRequest(organizationId, "Main Branch", "MAIN", "REG-1", "+911234567890",
                "branch@acme.test", "1 Main St", null, "Pune", "MH", "India", "411001",
                "Asia/Kolkata", "ACTIVE", false);
    }

    private static Organization organization(UUID id) throws Exception {
        Organization organization = new Organization();
        setField(organization, "id", id);
        return organization;
    }

    @Test
    void createValidatesOrganizationAndPersistsBranch() throws Exception {
        UUID organizationId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization(organizationId)));
        when(displayCodes.next("branch_code_seq", "BRN-")).thenReturn("BRN-000001");
        when(repository.save(any(Branch.class))).thenAnswer(invocation -> {
            Branch entity = invocation.getArgument(0);
            setField(entity, "id", id);
            return entity;
        });

        BranchResponse response = service.create(request(organizationId));

        assertThat(response.id()).isEqualTo(id);
        assertThat(response.organizationId()).isEqualTo(organizationId);
        assertThat(response.code()).isEqualTo("BRN-000001");
        assertThat(response.name()).isEqualTo("Main Branch");
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.setupStatus()).isEqualTo(Branch.SETUP_PENDING);
        verify(access).permission("BRANCH_CREATE");
        verify(access).requireOrganization(organizationId);
    }

    @Test
    void repeatedClientCodeGetsDistinctServerGeneratedCodes() throws Exception {
        UUID organizationId = UUID.randomUUID();
        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization(organizationId)));
        when(displayCodes.next("branch_code_seq", "BRN-")).thenReturn("BRN-000001", "BRN-000002");
        when(repository.save(any(Branch.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.create(request(organizationId)).code()).isEqualTo("BRN-000001");
        assertThat(service.create(request(organizationId)).code()).isEqualTo("BRN-000002");
        verify(displayCodes, org.mockito.Mockito.times(2)).next("branch_code_seq", "BRN-");
    }

    @Test
    void createThrowsNotFoundWhenOrganizationMissing() {
        UUID organizationId = UUID.randomUUID();
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(request(organizationId)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("ORGANIZATION_NOT_FOUND"));
        verify(repository, never()).save(any(Branch.class));
    }

    @Test
    void getThrowsNotFoundWhenEntityMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("BRANCH_NOT_FOUND"));
    }

    @Test
    void listUsesOrganizationAndStatusFiltersWhenBothProvided() {
        UUID organizationId = UUID.randomUUID();
        when(repository.findByOrganizationIdAndStatus(any(UUID.class), any(String.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(organizationId, "ACTIVE", 0, 20);

        verify(repository).findByOrganizationIdAndStatus(any(UUID.class), any(String.class), any(Pageable.class));
    }

    @Test
    void changeStatusNormalizesStatusAndRecordsAudit() throws Exception {
        UUID id = UUID.randomUUID();
        Branch entity = new Branch();
        setField(entity, "id", id);
        entity.setOrganization(organization(UUID.randomUUID()));
        entity.setStatus("ACTIVE");
        when(repository.findById(id)).thenReturn(Optional.of(entity));
        when(repository.save(any(Branch.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BranchResponse response = service.changeStatus(id, new BranchStatusRequest("inactive"));

        assertThat(response.status()).isEqualTo("INACTIVE");
        assertThat(response.setupStatus()).isEqualTo(Branch.SETUP_PENDING);
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void operationalStatusChangesPreserveCompletedSetup() throws Exception {
        UUID id = UUID.randomUUID();
        Branch entity = new Branch();
        setField(entity, "id", id);
        entity.setOrganization(organization(UUID.randomUUID()));
        entity.setStatus("ACTIVE");
        entity.setSetupStatus(Branch.SETUP_COMPLETED);
        when(repository.findById(id)).thenReturn(Optional.of(entity));
        when(repository.save(any(Branch.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BranchResponse response = service.changeStatus(id, new BranchStatusRequest("INACTIVE"));

        assertThat(response.status()).isEqualTo("INACTIVE");
        assertThat(response.setupStatus()).isEqualTo(Branch.SETUP_COMPLETED);
    }

    @Test
    void activatingBranchDoesNotCompleteSetup() throws Exception {
        UUID id = UUID.randomUUID();
        Branch entity = new Branch();
        setField(entity, "id", id);
        entity.setOrganization(organization(UUID.randomUUID()));
        entity.setStatus("INACTIVE");
        when(repository.findById(id)).thenReturn(Optional.of(entity));
        when(repository.save(any(Branch.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BranchResponse response = service.changeStatus(id, new BranchStatusRequest("ACTIVE"));

        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.setupStatus()).isEqualTo(Branch.SETUP_PENDING);
    }

    @Test
    void legacyResponseConstructorDefaultsToPending() {
        BranchResponse response = new BranchResponse(null, null, "Branch", null, null, null, null,
                null, null, null, null, null, null, "UTC", "ACTIVE", null, null);

        assertThat(response.setupStatus()).isEqualTo(Branch.SETUP_PENDING);
    }

    @Test
    void changeStatusRejectsUnsupportedStatus() throws Exception {
        UUID id = UUID.randomUUID();
        Branch entity = new Branch();
        setField(entity, "id", id);
        entity.setOrganization(organization(UUID.randomUUID()));
        when(repository.findById(id)).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> service.changeStatus(id, new BranchStatusRequest("CLOSED")))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(exception -> assertThat(((BusinessValidationException) exception).getCode())
                        .isEqualTo("BRANCH_STATUS_INVALID"));
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                field.set(target, value);
                return;
            } catch (NoSuchFieldException ignored) {
                type = type.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }
}
