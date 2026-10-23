package com.hms.roles.superadmin.company;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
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
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.roles.superadmin.company.dto.CompanyRequest;
import com.hms.roles.superadmin.company.dto.CompanyStatusRequest;
import com.hms.roles.superadmin.company.dto.CompanyResponse;
import com.hms.roles.superadmin.company.entity.Company;
import com.hms.roles.superadmin.company.repository.CompanyRepository;
import com.hms.roles.superadmin.company.service.CompanyService;
@ExtendWith(MockitoExtension.class)
class CompanyServiceTest {
    @Mock private com.hms.security.PlatformAccessService access;

    @Mock
    private CompanyRepository repository;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private CompanyService service;

    private static CompanyRequest request() {
        return new CompanyRequest("Acme Health", "Acme Health Pvt Ltd", "ACME", "ops@acme.test",
                "+911234567890", "https://acme.test", "1 Main St", null, "Pune", "MH", "India",
                "411001", "Asia/Kolkata", "INR", "ACTIVE");
    }

    @Test
    void createPersistsCompanyAndReturnsGeneratedIdentity() throws Exception {
        UUID id = UUID.randomUUID();
        when(repository.existsByCode("ACME")).thenReturn(false);
        when(repository.save(any(Company.class))).thenAnswer(invocation -> {
            Company entity = invocation.getArgument(0);
            setField(entity, "id", id);
            return entity;
        });

        CompanyResponse response = service.create(request());

        assertThat(response.id()).isEqualTo(id);
        assertThat(response.code()).isEqualTo("ACME");
        assertThat(response.name()).isEqualTo("Acme Health");
        assertThat(response.currencyCode()).isEqualTo("INR");
        assertThat(response.status()).isEqualTo("ACTIVE");
    }

    @Test
    void createThrowsConflictWhenCodeAlreadyExists() {
        when(repository.existsByCode("ACME")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request()))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("COMPANY_CODE_ALREADY_EXISTS"));
    }

    @Test
    void getThrowsNotFoundWhenEntityMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("COMPANY_NOT_FOUND"));
    }

    @Test
    void listUsesStatusFilterWhenProvided() {
        when(repository.findByStatus(any(String.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list("ACTIVE", 0, 20);

        verify(repository).findByStatus(any(String.class), any(Pageable.class));
    }

    @Test
    void listWithoutStatusUsesUnfilteredPage() {
        when(repository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        service.list("  ", 0, 20);

        verify(repository).findAll(any(Pageable.class));
    }

    @Test
    void changeStatusNormalizesStatusAndRecordsAudit() throws Exception {
        UUID id = UUID.randomUUID();
        Company entity = new Company();
        setField(entity, "id", id);
        entity.setStatus("ACTIVE");
        when(repository.findById(id)).thenReturn(Optional.of(entity));
        when(repository.save(any(Company.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CompanyResponse response = service.changeStatus(id, new CompanyStatusRequest("inactive"));

        assertThat(response.status()).isEqualTo("INACTIVE");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void changeStatusRejectsUnsupportedStatus() throws Exception {
        UUID id = UUID.randomUUID();
        Company entity = new Company();
        setField(entity, "id", id);
        when(repository.findById(id)).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> service.changeStatus(id, new CompanyStatusRequest("ARCHIVED")))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(exception -> assertThat(((BusinessValidationException) exception).getCode())
                        .isEqualTo("COMPANY_STATUS_INVALID"));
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
