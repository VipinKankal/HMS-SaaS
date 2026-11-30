package com.hms.modules.laboratory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;
import org.springframework.test.util.ReflectionTestUtils;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.code.ServiceCodeService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.laboratory.dto.request.LabTestMasterRequest;
import com.hms.modules.laboratory.dto.response.LabTestMasterResponse;
import com.hms.modules.laboratory.entity.LabTestMaster;
import com.hms.modules.laboratory.repository.LabTestMasterRepository;
import com.hms.modules.laboratory.repository.SampleTypeRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import com.hms.modules.laboratory.service.LabTestMasterService;
@ExtendWith(MockitoExtension.class)
class LabTestMasterServiceTest {

    @Mock
    private LabTestMasterRepository repository;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @Mock
    private SampleTypeRepository sampleTypeRepository;

    @Mock
    private JdbcTemplate jdbc;


    @Mock
    private ServiceCodeService serviceCodes;

    @InjectMocks
    private LabTestMasterService service;

    @BeforeEach
    void injectCollaborators() {
        ReflectionTestUtils.setField(service, "sampleTypeRepository", sampleTypeRepository);
        ReflectionTestUtils.setField(service, "jdbc", jdbc);
        ReflectionTestUtils.setField(service, "serviceCodes", serviceCodes);
    }

    @Test
    void createPersistsEntityWithOrganizationContext() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(serviceCodes.next("LAB")).thenReturn("LAB001");
        when(repository.save(any(LabTestMaster.class))).thenAnswer(invocation -> {
            LabTestMaster entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        LabTestMasterResponse response = service.create(new LabTestMasterRequest(
                "Complete Blood Count", "CBC", "Full blood picture", null, null, null, null));

        assertThat(response.id()).isNotNull();
        assertThat(response.organizationId()).isEqualTo(organizationId);
        assertThat(response.code()).isEqualTo("LAB001");
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.createdAt()).isNotNull();
    }

    @Test
    void createThrowsConflictOnDuplicateCode() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(serviceCodes.next("LAB")).thenReturn("LAB001");
        when(repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, "LAB001")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new LabTestMasterRequest(
                "Complete Blood Count", "CBC", null, null, null, null, null)))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("LAB_TEST_MASTER_CODE_CONFLICT"));
    }

    @Test
    void getThrowsResourceNotFoundWhenMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("LAB_TEST_MASTER_NOT_FOUND"));
    }

    @Test
    void deleteArchivesEntityWithoutRemovingIt() {
        UUID organizationId = UUID.randomUUID();
        LabTestMaster entity = new LabTestMaster();
        entity.setId(UUID.randomUUID());
        entity.setOrganizationId(organizationId);
        when(repository.findForUpdate(entity.getId())).thenReturn(Optional.of(entity));
        when(repository.save(any(LabTestMaster.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LabTestMasterResponse response = service.delete(entity.getId(), "Test retired");

        assertThat(response.status()).isEqualTo("ARCHIVED");
    }

    @Test
    void hardDeleteBlocksArchivedTestsWithHistoricalReferences() {
        UUID id = UUID.randomUUID();
        LabTestMaster entity = new LabTestMaster();
        entity.setId(id);
        entity.setOrganizationId(UUID.randomUUID());
        entity.setStatus("ARCHIVED");
        when(repository.findForUpdate(id)).thenReturn(Optional.of(entity));
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), any(Object[].class))).thenReturn(true);

        assertThatThrownBy(() -> service.hardDelete(id))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Historical laboratory orders");

        verify(repository, never()).delete(any(LabTestMaster.class));
        verify(auditService, never()).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void listUsesStatusFilterWhenProvided() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        when(repository.findForOwner(eq(organizationId), eq("ACTIVE"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list("ACTIVE", 0, 20);

        verify(repository).findForOwner(eq(organizationId), eq("ACTIVE"), any(Pageable.class));
    }
    @Test
    void getRejectsServiceFromAnotherBranch() {
        UUID id = UUID.randomUUID();
        LabTestMaster test = new LabTestMaster(); test.setBranchId(UUID.randomUUID());
        when(repository.findById(id)).thenReturn(Optional.of(test));
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());
        assertThatThrownBy(() -> service.get(id)).isInstanceOf(AuthorizationException.class);
    }
}
