package com.hms.modules.laboratory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.security.AuthorizationService;
import com.hms.modules.laboratory.dto.request.LabPackageCompositionRequest;
import com.hms.modules.laboratory.dto.request.LabPackageRequest;
import com.hms.modules.laboratory.entity.LabPackage;
import com.hms.modules.laboratory.repository.LabPackageRepository;
import com.hms.modules.laboratory.repository.LabPackageCompositionVersionRepository;
import com.hms.modules.laboratory.repository.LabPackageCompositionItemRepository;
import com.hms.modules.laboratory.repository.LabTestMasterRepository;
import com.hms.modules.laboratory.service.LabPackageService;
import com.hms.modules.laboratory.mapper.LabPackageMapper;
import com.hms.modules.notification.service.NotificationService;

@ExtendWith(MockitoExtension.class)
class LabPackageServiceTest {

    @Mock private LabPackageRepository packageRepository;
    @Mock private LabPackageCompositionVersionRepository versionRepository;
    @Mock private LabPackageCompositionItemRepository itemRepository;
    @Mock private LabTestMasterRepository testRepository;
    @Mock private AuthorizationService authorizationService;
    @Mock private AuditService auditService;
    @Mock private LabPackageMapper mapper;
    @Mock private NotificationService notifications;
    @Mock private JdbcTemplate jdbc;

    @InjectMocks private LabPackageService service;

    @Test void createRejectsDuplicateCode() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(packageRepository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, "PKG-001")).thenReturn(true);

        assertThatThrownBy(() -> service.create(
                new LabPackageRequest("PKG-001", "Package", null, "ACTIVE"),
                new LabPackageCompositionRequest(List.of(UUID.randomUUID()))))
                .isInstanceOf(ConflictException.class)
                .satisfies(ex -> assertThat(((ConflictException) ex).getCode()).isEqualTo("LAB_PACKAGE_CODE_CONFLICT"));
    }

    @Test void createRejectsEmptyComposition() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(packageRepository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, "PKG-001")).thenReturn(false);

        assertThatThrownBy(() -> service.create(
                new LabPackageRequest("PKG-001", "Package", null, "ACTIVE"),
                new LabPackageCompositionRequest(List.of())))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(ex -> assertThat(((BusinessValidationException) ex).getCode()).isEqualTo("LAB_PACKAGE_COMPOSITION_EMPTY"));
    }

    @Test void setStatusRejectsInvalid() {
        UUID organizationId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        LabPackage pack = new LabPackage();
        pack.setId(id);
        pack.setOrganizationId(organizationId);
        when(packageRepository.findById(id)).thenReturn(Optional.of(pack));

        assertThatThrownBy(() -> service.setStatus(id, "INVALID"))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(ex -> assertThat(((BusinessValidationException) ex).getCode()).isEqualTo("LAB_PACKAGE_STATUS_INVALID"));
    }

    @Test void listIsTenantScoped() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(packageRepository.findByOrganizationId(any(UUID.class), any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(org.springframework.data.domain.Page.empty());

        service.list(null, 0, 20);
        verify(packageRepository).findByOrganizationId(any(UUID.class), any(org.springframework.data.domain.Pageable.class));
    }
}
