package com.hms.modules.radiology;


import org.junit.jupiter.api.Test;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.security.AuthorizationService;
import com.hms.modules.radiology.dto.request.RadiologyModalityRequest;
import com.hms.modules.radiology.dto.response.RadiologyModalityResponse;
import com.hms.modules.radiology.entity.RadiologyModality;
import com.hms.modules.radiology.repository.RadiologyModalityRepository;
import com.hms.modules.radiology.service.RadiologyModalityService;
@ExtendWith(MockitoExtension.class)
class RadiologyModalityServiceTest {

    @Mock
    private RadiologyModalityRepository repository;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private RadiologyModalityService service;

    @Test
    void createAppliesOrganizationAndBranchContext() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.save(any(RadiologyModality.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RadiologyModalityRequest request = new RadiologyModalityRequest(
                "CT Scanner", "CT-01", null, "CTSCAN", "Room 1", null);
        RadiologyModalityResponse response = service.create(request);

        assertThat(response.organizationId()).isEqualTo(organizationId);
        assertThat(response.branchId()).isEqualTo(branchId);
        assertThat(response.status()).isEqualTo("ACTIVE");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createRejectsDuplicateCode() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, "CT-01")).thenReturn(true);

        RadiologyModalityRequest request = new RadiologyModalityRequest(
                "CT Scanner", "CT-01", null, "CTSCAN", "Room 1", null);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any(RadiologyModality.class));
    }

    @Test
    void updateAppliesNewValuesAndKeepsOrganization() {
        UUID organizationId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        RadiologyModality entity = new RadiologyModality();
        entity.setId(id);
        entity.setOrganizationId(organizationId);
        entity.setCode("OLD");
        when(repository.findById(id)).thenReturn(Optional.of(entity));
        when(repository.save(any(RadiologyModality.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RadiologyModalityRequest request = new RadiologyModalityRequest(
                "MRI Scanner", "MRI-01", UUID.randomUUID(), "MRISCAN", "Room 2", "ACTIVE");
        RadiologyModalityResponse response = service.update(id, request);

        assertThat(response.name()).isEqualTo("MRI Scanner");
        assertThat(response.code()).isEqualTo("MRI-01");
        assertThat(response.organizationId()).isEqualTo(organizationId);
    }

    @Test
    void listUsesStatusFilterWhenProvided() {
        when(repository.findByStatus(eq("ACTIVE"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list("ACTIVE", 0, 20);

        verify(repository).findByStatus(eq("ACTIVE"), any(Pageable.class));
    }

    @Test
    void listFallsBackToAll() {
        when(repository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        service.list(null, 0, 20);

        verify(repository).findAll(any(Pageable.class));
    }

    @Test
    void deleteInactivates() {
        UUID organizationId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        RadiologyModality entity = new RadiologyModality();
        entity.setId(id);
        entity.setOrganizationId(organizationId);
        entity.setStatus("ACTIVE");
        when(repository.findById(id)).thenReturn(Optional.of(entity));
        when(repository.save(any(RadiologyModality.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RadiologyModalityResponse response = service.delete(id);

        assertThat(response.status()).isEqualTo("INACTIVE");
        assertThat(response.id()).isEqualTo(id);
    }

    @Test
    void getThrowsWhenMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
    }
}