package com.hms.modules.ipd;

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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.ipd.dto.request.AdmissionTypeRequest;
import com.hms.modules.ipd.dto.response.AdmissionTypeResponse;
import com.hms.modules.ipd.dto.response.AdmissionTypeOptionResponse;
import com.hms.modules.ipd.entity.AdmissionType;
import com.hms.modules.ipd.repository.AdmissionTypeRepository;
import com.hms.modules.ipd.service.AdmissionTypeService;
@ExtendWith(MockitoExtension.class)
class AdmissionTypeServiceTest {

    @Mock
    private AdmissionTypeRepository repository;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private AdmissionTypeService service;

    @Test
    void createPersistsWithOrganizationScope() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, "ELECTIVE")).thenReturn(false);
        when(repository.save(any(AdmissionType.class))).thenAnswer(invocation -> {
            AdmissionType entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        AdmissionTypeResponse response = service.create(new AdmissionTypeRequest("Elective", "ELECTIVE", null));

        assertThat(response.id()).isNotNull();
        assertThat(response.organizationId()).isEqualTo(organizationId);
        assertThat(response.status()).isEqualTo("ACTIVE");
        verify(auditService).record(any());
    }

    @Test
    void createRejectsDuplicateCode() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, "ELECTIVE")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new AdmissionTypeRequest("Elective", "ELECTIVE", null)))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("ADMISSION_TYPE_CODE_ALREADY_EXISTS"));
    }

    @Test
    void getThrowsWhenMissing() {
        UUID id = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(repository.findByIdAndOrganizationId(id, organizationId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("ADMISSION_TYPE_NOT_FOUND"));
    }

    @Test
    void listUsesStatusFilterWhenProvided() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(repository.findByOrganizationIdAndStatus(eq(organizationId), eq("ACTIVE"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list("ACTIVE", 0, 20);

        verify(repository).findByOrganizationIdAndStatus(eq(organizationId), eq("ACTIVE"), any(Pageable.class));
    }

    @Test
    void listWithoutStatusStillScopesToCurrentOrganization() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(repository.findByOrganizationId(eq(organizationId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(null, 0, 20);

        verify(repository).findByOrganizationId(eq(organizationId), any(Pageable.class));
    }

    @Test
    void optionsReturnsAllApprovedEnumCodesAndLabelsInStableOrder() {
        when(authorizationService.requireOrganizationId()).thenReturn(UUID.randomUUID());

        assertThat(service.options()).containsExactly(
                new AdmissionTypeOptionResponse("EMERGENCY", "Emergency"),
                new AdmissionTypeOptionResponse("ELECTIVE", "Elective"),
                new AdmissionTypeOptionResponse("MEDICAL", "Medical"),
                new AdmissionTypeOptionResponse("SURGICAL", "Surgical"),
                new AdmissionTypeOptionResponse("MATERNITY", "Maternity"),
                new AdmissionTypeOptionResponse("DAY_CARE", "Day Care"),
                new AdmissionTypeOptionResponse("OBSERVATION", "Observation"),
                new AdmissionTypeOptionResponse("TRANSFER", "Inter-hospital Transfer"));

        verify(authorizationService).requireOrganizationId();
    }
}
