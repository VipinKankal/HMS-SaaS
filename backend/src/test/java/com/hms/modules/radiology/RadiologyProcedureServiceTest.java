package com.hms.modules.radiology;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.modules.audit.service.AuditService;
import com.hms.common.code.ServiceCodeService;
import com.hms.modules.pricing.repository.ServicePriceVersionRepository;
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


    @Mock
    private ServicePriceVersionRepository priceVersions;


    @Mock
    private ServiceCodeService serviceCodes;

    @InjectMocks
    private RadiologyProcedureService service;

    @Test
    void getRejectsProcedureFromAnotherBranch() {
        UUID id = UUID.randomUUID();
        RadiologyProcedure procedure = new RadiologyProcedure(); procedure.setBranchId(UUID.randomUUID());
        when(repository.findById(id)).thenReturn(Optional.of(procedure));
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());
        assertThatThrownBy(() -> service.get(id)).isInstanceOf(AuthorizationException.class);
    }

    @Test
    void createAppliesOrganizationContextAndDefaultsStatus() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(serviceCodes.next("RAD")).thenReturn("RAD001");
        when(repository.save(any(RadiologyProcedure.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RadiologyProcedureRequest request = new RadiologyProcedureRequest(
                "Chest X-Ray", "XRC", null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, 15, null);
        RadiologyProcedureResponse response = service.create(request);

        assertThat(response.organizationId()).isEqualTo(organizationId);
        assertThat(response.code()).isEqualTo("RAD001");
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.version()).isEqualTo(1);
        assertThat(response.price()).isNull();
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createRejectsSupplierPrice() {
        RadiologyProcedureRequest request = new RadiologyProcedureRequest(
                "Chest X-Ray", "XRC", null, null, null, null, null, null, null, null, null, null, null, null, null,
                new BigDecimal("150.00"), null, null);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                .satisfies(exception -> assertThat(((com.hms.common.exception.BusinessValidationException) exception).getCode())
                        .isEqualTo("OWNER_PRICING_REQUIRED"));
        verify(repository, never()).save(any(RadiologyProcedure.class));
    }

    @Test
    void createRejectsDuplicateCode() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(serviceCodes.next("RAD")).thenReturn("RAD001");
        when(repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, "RAD001")).thenReturn(true);

        RadiologyProcedureRequest request = new RadiologyProcedureRequest(
                "Chest X-Ray", "XRC", null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null);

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
        category.setStatus("ACTIVE");
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(serviceCodes.next("RAD")).thenReturn("RAD001");
        when(categoryRepository.findForUpdateByIdAndOrganizationId(categoryId, organizationId))
                .thenReturn(Optional.of(category));
        when(repository.save(any(RadiologyProcedure.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RadiologyProcedureRequest request = new RadiologyProcedureRequest(
                "Chest X-Ray", "XRC", categoryId, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null);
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
        entity.setCode("XRCP");
        entity.setStatus("ACTIVE");
        when(repository.findById(id)).thenReturn(Optional.of(entity));
        when(repository.save(any(RadiologyProcedure.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RadiologyProcedureRequest request = new RadiologyProcedureRequest(
                "Chest X-Ray PA", "XRCP", null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, 20, "ACTIVE");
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
        entity.setCode("XRCP");

        RadiologyProcedureRequest request = new RadiologyProcedureRequest(
                "Chest X-Ray", "XRC", null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null);

        assertThatThrownBy(() -> service.update(id, request)).isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any(RadiologyProcedure.class));
    }

    @Test
    void createRequiresHospitalAdminRole() {
        doThrow(new AuthorizationException("ACCESS_DENIED", "Missing required role: HOSPITAL_ADMIN"))
                .when(authorizationService).requireRole("HOSPITAL_ADMIN");

        assertThatThrownBy(() -> service.create(new RadiologyProcedureRequest(
                "Chest X-Ray", "XRC", null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null)))
                .isInstanceOf(AuthorizationException.class);
    }

    @Test
    void updateRejectsSupplierPrice() {
        UUID organizationId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        RadiologyProcedure entity = new RadiologyProcedure();
        entity.setId(id);
        entity.setOrganizationId(organizationId);

        RadiologyProcedureRequest request = new RadiologyProcedureRequest(
                "Chest X-Ray", "XRC", null, null, null, null, null, null, null, null, null, null, null, null, null,
                new BigDecimal("200.00"), null, null);

        assertThatThrownBy(() -> service.update(id, request))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(exception -> assertThat(((BusinessValidationException) exception).getCode())
                        .isEqualTo("OWNER_PRICING_REQUIRED"));
    }

    @Test
    void createBulkSavesAllServices() {
        UUID organizationId = UUID.randomUUID();
        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(serviceCodes.next("RAD")).thenReturn("RAD001", "RAD002");
        when(repository.saveAll(anyList())).thenAnswer(invocation -> {
            List<RadiologyProcedure> input = invocation.getArgument(0);
            for (int i = 0; i < input.size(); i++) {
                input.get(i).setId(i == 0 ? id1 : id2);
            }
            return input;
        });

        List<RadiologyProcedureResponse> responses = service.createBulk(List.of(
                new RadiologyProcedureRequest("Chest X-Ray", "XRC", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null),
                new RadiologyProcedureRequest("CT Scan", "CT1", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null)));

        assertThat(responses).hasSize(2);
        assertThat(responses.get(0).id()).isEqualTo(id1);
        assertThat(responses.get(1).id()).isEqualTo(id2);
        verify(repository).saveAll(anyList());
    }

    @Test
    void createBulkRejectsDuplicateCode() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(serviceCodes.next("RAD")).thenReturn("RAD001", "RAD002");
        when(repository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        var created = service.createBulk(List.of(
                new RadiologyProcedureRequest("Chest X-Ray", "XRC", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null),
                new RadiologyProcedureRequest("Chest X-Ray Duplicate", "XRC", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null)));
        assertThat(created).extracting(RadiologyProcedureResponse::code).containsExactly("RAD001", "RAD002");
    }

    @Test
    void pricingStatusReturnsPricingRequiredWhenNoVersion() {
        UUID organizationId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        RadiologyProcedure entity = new RadiologyProcedure();
        entity.setId(id);
        entity.setOrganizationId(organizationId);
        entity.setStatus("ACTIVE");
        when(repository.findById(id)).thenReturn(Optional.of(entity));
        when(priceVersions.findByService(organizationId, "RADIOLOGY_PROCEDURE", id, null))
                .thenReturn(List.of());

        Map<String, Object> status = service.pricingStatus(id);

        assertThat(status.get("pricingStatus")).isEqualTo("PRICING_REQUIRED");
    }
}
