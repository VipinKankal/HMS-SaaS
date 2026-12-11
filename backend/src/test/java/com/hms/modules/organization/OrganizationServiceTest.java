package com.hms.modules.organization;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.organization.dto.request.OrganizationRequest;
import com.hms.modules.organization.dto.request.OrganizationStatusRequest;
import com.hms.modules.organization.dto.response.OrganizationResponse;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.organization.service.OrganizationService;
import com.hms.modules.patientbilling.service.PaymentMethodService;
@ExtendWith(MockitoExtension.class)
class OrganizationServiceTest {
    @Mock private com.hms.security.TenantAdministrationAccessService access;
    @Mock private com.hms.common.code.DisplayCodeService displayCodes;

    @Mock
    private OrganizationRepository repository;

    @Mock
    private AuditService auditService;

    @Mock
    private PaymentMethodService paymentMethodService;

    private OrganizationService service;

    @BeforeEach
    void createService() {
        service = new OrganizationService(repository, access, auditService, displayCodes, paymentMethodService,
                "http://{slug}.hms.com:3039/login");
    }

    private static OrganizationRequest request() {
        return new OrganizationRequest("Acme Hospital", "Acme Hospital Pvt Ltd", "HOSP",
                "REG-1", "hospital@acme.test", "+911234567890", "1 Main St", null, "Pune", "MH",
                "India", "411001", "Asia/Kolkata", "INR", "ACTIVE");
    }

    @Test
    void createPersistsOrganization() throws Exception {
        UUID id = UUID.randomUUID();
        when(displayCodes.next("hospital_code_seq", "HSP-")).thenReturn("HSP-000001");
        when(repository.save(any(Organization.class))).thenAnswer(invocation -> {
            Organization entity = invocation.getArgument(0);
            setField(entity, "id", id);
            return entity;
        });

        OrganizationResponse response = service.create(request());

        assertThat(response.id()).isEqualTo(id);
        assertThat(response.code()).isEqualTo("HSP-000001");
        assertThat(response.name()).isEqualTo("Acme Hospital");
        verify(paymentMethodService).ensureDefaultMethods(id);
        verify(access).permission("ORGANIZATION_CREATE");
    }

    @Test
    void repeatedClientCodeGetsDistinctServerGeneratedCodes() throws Exception {
        when(displayCodes.next("hospital_code_seq", "HSP-")).thenReturn("HSP-000001", "HSP-000002");
        when(repository.save(any(Organization.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.create(request()).code()).isEqualTo("HSP-000001");
        assertThat(service.create(request()).code()).isEqualTo("HSP-000002");
        verify(displayCodes, org.mockito.Mockito.times(2)).next("hospital_code_seq", "HSP-");
    }

    @Test
    void getThrowsNotFoundWhenEntityMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("ORGANIZATION_NOT_FOUND"));
    }

    @Test
    void listUsesStatusFilterWhenProvided() {
        when(repository.findByStatus(any(String.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list("ACTIVE", 0, 20);

        verify(repository).findByStatus(any(String.class), any(Pageable.class));
    }

    @Test
    void changeStatusNormalizesStatusAndRecordsAudit() throws Exception {
        UUID id = UUID.randomUUID();
        Organization entity = new Organization();
        setField(entity, "id", id);
        entity.setStatus("ACTIVE");
        when(repository.findById(id)).thenReturn(Optional.of(entity));
        when(repository.save(any(Organization.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrganizationResponse response = service.changeStatus(id, new OrganizationStatusRequest("inactive"));

        assertThat(response.status()).isEqualTo("INACTIVE");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void changeStatusRejectsUnsupportedStatus() throws Exception {
        UUID id = UUID.randomUUID();
        Organization entity = new Organization();
        setField(entity, "id", id);
        when(repository.findById(id)).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> service.changeStatus(id, new OrganizationStatusRequest("DELETED")))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(exception -> assertThat(((BusinessValidationException) exception).getCode())
                        .isEqualTo("ORGANIZATION_STATUS_INVALID"));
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
