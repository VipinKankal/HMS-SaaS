package com.hms.modules.radiology;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.security.AuthorizationService;
import com.hms.modules.radiology.dto.request.RadiologyProcedureRequest;
import com.hms.modules.radiology.dto.response.RadiologyProcedureResponse;
import com.hms.modules.radiology.entity.RadiologyProcedure;
import com.hms.modules.radiology.entity.RadiologyProcedureCategory;
import com.hms.modules.radiology.repository.RadiologyProcedureCategoryRepository;
import com.hms.modules.radiology.repository.RadiologyProcedureRepository;
import com.hms.modules.radiology.service.RadiologyProcedureService;
@ExtendWith(MockitoExtension.class)
class RadiologyProcedureServiceTest {

    @Mock
    private RadiologyProcedureRepository repository;

    @Mock
    private RadiologyProcedureCategoryRepository categoryRepository;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private RadiologyProcedureService service;

    @Test
    void createAppliesOrganizationContextAndDefaultsStatus() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(repository.save(any(RadiologyProcedure.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RadiologyProcedureRequest request = new RadiologyProcedureRequest(
                "Chest X-Ray", "XRC", null, new BigDecimal("150.00"), 15, null);
        RadiologyProcedureResponse response = service.create(request);

        assertThat(response.organizationId()).isEqualTo(organizationId);
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.price()).isEqualByComparingTo("150.00");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createRejectsDuplicateCode() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, "XRC")).thenReturn(true);

        RadiologyProcedureRequest request = new RadiologyProcedureRequest(
                "Chest X-Ray", "XRC", null, null, null, null);

        assertThatThrownBy(() -> service.create(request)).isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any(RadiologyProcedure.class));
    }

    @Test
    void createValidatesCategoryOrganizationWhenProvided() {
        UUID organizationId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        RadiologyProcedureCategory category = new RadiologyProcedureCategory();
        category.setId(categoryId);
        category.setOrganizationId(organizationId);
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category));
        when(repository.save(any(RadiologyProcedure.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RadiologyProcedureRequest request = new RadiologyProcedureRequest(
                "Chest X-Ray", "XRC", categoryId, null, null, null);
        RadiologyProcedureResponse response = service.create(request);

        assertThat(response.categoryId()).isEqualTo(categoryId);
    }

    @Test
    void updateAppliesNewValues() {
        UUID organizationId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        RadiologyProcedure entity = new RadiologyProcedure();
        entity.setId(id);
        entity.setOrganizationId(organizationId);
        when(repository.findById(id)).thenReturn(Optional.of(entity));
        when(repository.save(any(RadiologyProcedure.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RadiologyProcedureRequest request = new RadiologyProcedureRequest(
                "Chest X-Ray PA", "XRCP", null, new BigDecimal("200.00"), 20, "ACTIVE");
        RadiologyProcedureResponse response = service.update(id, request);

        assertThat(response.name()).isEqualTo("Chest X-Ray PA");
        assertThat(response.durationMinutes()).isEqualTo(20);
    }

    @Test
    void updateRejectsDuplicateCodeOnAnotherEntity() {
        UUID organizationId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        RadiologyProcedure entity = new RadiologyProcedure();
        entity.setId(id);
        entity.setOrganizationId(organizationId);
        when(repository.findById(id)).thenReturn(Optional.of(entity));
        when(repository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(organizationId, "XRC", id)).thenReturn(true);

        RadiologyProcedureRequest request = new RadiologyProcedureRequest(
                "Chest X-Ray", "XRC", null, null, null, null);

        assertThatThrownBy(() -> service.update(id, request)).isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any(RadiologyProcedure.class));
    }
}