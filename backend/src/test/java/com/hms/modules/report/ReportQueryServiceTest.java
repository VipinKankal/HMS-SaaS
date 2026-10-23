package com.hms.modules.report;

import com.hms.modules.report.provider.ReportRegistry;


import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthenticatedUser;
import com.hms.security.AuthorizationService;
import com.hms.modules.report.dto.response.ReportColumn;
import com.hms.modules.report.dto.response.ReportDefinitionResponse;
import com.hms.modules.report.dto.response.ReportPageResponse;
import com.hms.modules.report.entity.ReportDefinition;
import com.hms.modules.report.security.ReportPermissions;
import com.hms.modules.report.service.ReportDataProvider;
import com.hms.modules.report.service.ReportQueryService;
@ExtendWith(MockitoExtension.class)
class ReportQueryServiceTest {

    @Mock private ReportRegistry registry;
    @Mock private ReportDataProvider provider;
    @Mock private AuthorizationService authorizationService;

    private ReportQueryService service;

    private final UUID organizationId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new ReportQueryService(registry, authorizationService);
    }

    private AuthenticatedUser user() {
        return new AuthenticatedUser(UUID.randomUUID(), UUID.randomUUID(), organizationId, branchId,
                Set.of(), Set.of(), 1L);
    }

    private ReportDefinition definition() {
        return new ReportDefinition("PATIENT_REGISTER", "Patient Register", "PATIENT",
                ReportPermissions.VIEW,
                List.of(new ReportColumn("uhid", "UHID"), new ReportColumn("status", "Status")),
                provider);
    }

    @Test
    void listDefinitionsRequiresViewPermissionAndMapsColumns() {
        when(registry.definitions()).thenReturn(List.of(definition()));

        List<ReportDefinitionResponse> definitions = service.listDefinitions();

        assertThat(definitions).hasSize(1);
        assertThat(definitions.get(0).code()).isEqualTo("PATIENT_REGISTER");
        assertThat(definitions.get(0).columns()).extracting(value -> value.key()).containsExactly("uhid", "status");
    }

    @Test
    void runScopesQueryToServerDerivedTenant() {
        lenient().when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        lenient().when(authorizationService.currentUser()).thenReturn(user());
        when(registry.require("PATIENT_REGISTER")).thenReturn(definition());
        Page<Map<String, Object>> page = new PageImpl<>(List.of(Map.of("uhid", "U-1")),
                PageRequest.of(0, 20), 1);
        when(provider.search(any(), any(), any(), any())).thenReturn(page);

        ReportPageResponse response = service.run("PATIENT_REGISTER", Map.of("status", "ACTIVE"), 0, 20);

        assertThat(response.code()).isEqualTo("PATIENT_REGISTER");
        assertThat(response.rows().content()).hasSize(1);

        ArgumentCaptor<UUID> orgCaptor = ArgumentCaptor.forClass(UUID.class);
        ArgumentCaptor<UUID> branchCaptor = ArgumentCaptor.forClass(UUID.class);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        org.mockito.Mockito.verify(provider)
                .search(orgCaptor.capture(), branchCaptor.capture(), any(), pageableCaptor.capture());
        assertThat(orgCaptor.getValue()).isEqualTo(organizationId);
        assertThat(branchCaptor.getValue()).isEqualTo(branchId);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(20);
    }

    @Test
    void runRejectsUnknownReport() {
        lenient().when(authorizationService.currentUser()).thenReturn(user());
        when(registry.require("NOPE")).thenThrow(
                new ResourceNotFoundException("REPORT_NOT_FOUND", "not available"));

        assertThatThrownBy(() -> service.run("NOPE", Map.of(), 0, 20))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void runFailsWhenViewPermissionMissing() {
        doThrow(new AuthorizationException("ACCESS_DENIED", "denied"))
                .when(authorizationService).requirePermission(eq(ReportPermissions.VIEW));

        assertThatThrownBy(() -> service.listDefinitions())
                .isInstanceOf(AuthorizationException.class);
    }
}
