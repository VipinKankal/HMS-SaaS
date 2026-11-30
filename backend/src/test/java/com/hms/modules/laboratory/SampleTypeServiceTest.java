package com.hms.modules.laboratory;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.ConflictException;
import com.hms.modules.laboratory.dto.request.SampleTypeRequest;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.laboratory.entity.SampleType;
import com.hms.modules.laboratory.repository.LabTestMasterRepository;
import com.hms.modules.laboratory.repository.SampleTypeRepository;
import com.hms.modules.laboratory.service.SampleTypeService;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SampleTypeServiceTest {

    @Mock
    private SampleTypeRepository repository;

    @Mock
    private LabTestMasterRepository labTests;

    @Mock
    private AuthorizationService authorization;

    @Mock
    private AuditService audit;

    @Mock
    private JdbcTemplate jdbc;

    private SampleTypeService service;

    @BeforeEach
    void setUp() {
        service = new SampleTypeService(repository, labTests, authorization, audit, null, jdbc);
    }

    @Test
    void archiveRejectsSampleTypeUsedByAnActiveTest() {
        UUID organizationId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        SampleType sampleType = new SampleType();
        sampleType.setId(id);
        sampleType.setOrganizationId(organizationId);
        sampleType.setStatus("ACTIVE");
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(repository.findForUpdateByIdAndOrganizationId(id, organizationId)).thenReturn(Optional.of(sampleType));
        when(labTests.existsByOrganizationIdAndSampleTypeIdAndStatusAndDeletedAtIsNull(
                organizationId, id, "ACTIVE")).thenReturn(true);

        assertThatThrownBy(() -> service.delete(id, "Sample type retired"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("laboratory tests");

        verify(repository, never()).save(any(SampleType.class));
        verify(audit, never()).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void archiveOfInactiveSampleTypeRejectsAnyExistingTestReference() {
        UUID organizationId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        SampleType sampleType = new SampleType();
        sampleType.setId(id);
        sampleType.setOrganizationId(organizationId);
        sampleType.setStatus("INACTIVE");
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(repository.findForUpdateByIdAndOrganizationId(id, organizationId)).thenReturn(Optional.of(sampleType));
        when(labTests.existsByOrganizationIdAndSampleTypeId(organizationId, id)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(id, "Sample type retired"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("laboratory tests");

        verify(repository, never()).save(any(SampleType.class));
        verify(audit, never()).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void archiveRequiresHospitalAdminBeforeLoadingTheSampleType() {
        UUID id = UUID.randomUUID();
        doThrow(new AuthorizationException("ACCESS_DENIED", "Missing role"))
                .when(authorization).requireRole("HOSPITAL_ADMIN");

        assertThatThrownBy(() -> service.delete(id, "Sample type retired"))
                .isInstanceOf(AuthorizationException.class);

        verify(repository, never()).findForUpdateByIdAndOrganizationId(any(), any());
        verify(repository, never()).save(any(SampleType.class));
        verify(audit, never()).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void hardDeleteBlocksArchivedSampleTypesWithTestOrSampleReferences() {
        UUID organizationId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        SampleType sampleType = new SampleType();
        sampleType.setId(id);
        sampleType.setOrganizationId(organizationId);
        sampleType.setStatus("ARCHIVED");
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(repository.findForUpdateByIdAndOrganizationId(id, organizationId)).thenReturn(Optional.of(sampleType));
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), any(Object[].class))).thenReturn(true);

        assertThatThrownBy(() -> service.hardDelete(id))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("sample history");

        verify(repository, never()).delete(any(SampleType.class));
        verify(audit, never()).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void archiveWrapperHasItsOwnTransactionBoundary() throws NoSuchMethodException {
        assertThat(SampleTypeService.class.getMethod("delete", UUID.class, String.class)
                .getAnnotation(Transactional.class)).isNotNull();
    }

    @Test
    void updateCannotChangeStatusOutsideTheReasonedStatusWorkflow() {
        UUID organizationId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        SampleType sampleType = new SampleType();
        sampleType.setId(id);
        sampleType.setOrganizationId(organizationId);
        sampleType.setName("Blood");
        sampleType.setCode("LS001");
        sampleType.setStatus("ACTIVE");
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(repository.findForUpdateByIdAndOrganizationId(id, organizationId))
                .thenReturn(Optional.of(sampleType));

        assertThatThrownBy(() -> service.update(id,
                new SampleTypeRequest("Blood", "LS001", null, null, "INACTIVE")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("status workflow");

        verify(repository, never()).save(any(SampleType.class));
    }
}
