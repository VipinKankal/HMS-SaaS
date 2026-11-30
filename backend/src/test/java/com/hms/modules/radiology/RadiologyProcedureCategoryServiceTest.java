package com.hms.modules.radiology;

import com.hms.common.code.ServiceCodeService;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.radiology.dto.request.RadiologyProcedureCategoryRequest;
import com.hms.modules.radiology.entity.RadiologyProcedureCategory;
import com.hms.modules.radiology.repository.RadiologyProcedureCategoryRepository;
import com.hms.modules.radiology.repository.RadiologyProcedureRepository;
import com.hms.modules.radiology.service.RadiologyProcedureCategoryService;
import com.hms.security.AuthorizationService;
import com.hms.common.exception.ConflictException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RadiologyProcedureCategoryServiceTest {

    @Mock
    private RadiologyProcedureCategoryRepository repository;

    @Mock
    private RadiologyProcedureRepository procedures;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @Mock
    private ServiceCodeService serviceCodes;

    @InjectMocks
    private RadiologyProcedureCategoryService service;

    @Test
    void createGeneratesCodeWhenCategoryCodeIsOmitted() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(serviceCodes.next("RC")).thenReturn("RC001");
        when(repository.save(any(RadiologyProcedureCategory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.create(new RadiologyProcedureCategoryRequest(
                "Imaging", null, "Imaging procedures", "ACTIVE"));

        assertThat(response.code()).isEqualTo("RC001");
        assertThat(response.name()).isEqualTo("Imaging");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void archiveRejectsCategoryReferencedByRadiologyServices() {
        UUID organizationId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        RadiologyProcedureCategory category = new RadiologyProcedureCategory();
        category.setId(categoryId);
        category.setOrganizationId(organizationId);
        category.setStatus("ACTIVE");
        when(repository.findForUpdate(categoryId)).thenReturn(java.util.Optional.of(category));
        when(procedures.existsByOrganizationIdAndCategoryId(organizationId, categoryId)).thenReturn(true);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.delete(categoryId, "Category retired"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("radiology services");

        org.mockito.Mockito.verify(repository, org.mockito.Mockito.never())
                .save(any(RadiologyProcedureCategory.class));
        org.mockito.Mockito.verify(auditService, org.mockito.Mockito.never())
                .record(any(AuditService.AuditEntry.class));
    }

    @Test
    void archiveWrapperHasItsOwnTransactionBoundary() throws NoSuchMethodException {
        org.assertj.core.api.Assertions.assertThat(
                RadiologyProcedureCategoryService.class.getMethod("delete", UUID.class, String.class)
                        .getAnnotation(Transactional.class))
                .isNotNull();
    }
}
