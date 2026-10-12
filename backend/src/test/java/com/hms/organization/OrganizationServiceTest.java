package com.hms.organization;

import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.company.Company;
import com.hms.company.CompanyRepository;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrganizationServiceTest {
    @Mock private com.hms.common.security.TenantAdministrationAccessService access;

    @Mock
    private OrganizationRepository repository;

    @Mock
    private CompanyRepository companyRepository;

    @InjectMocks
    private OrganizationService service;

    private static OrganizationRequest request(UUID companyId) {
        return new OrganizationRequest(companyId, "Acme Hospital", "Acme Hospital Pvt Ltd", "HOSP",
                "REG-1", "hospital@acme.test", "+911234567890", "1 Main St", null, "Pune", "MH",
                "India", "411001", "Asia/Kolkata", "INR", "ACTIVE");
    }

    private static Company company(UUID id) throws Exception {
        Company company = new Company();
        setField(company, "id", id);
        return company;
    }

    @Test
    void createValidatesCompanyAndPersistsOrganization() throws Exception {
        UUID companyId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company(companyId)));
        when(repository.existsByCompanyIdAndCode(companyId, "HOSP")).thenReturn(false);
        when(repository.save(any(Organization.class))).thenAnswer(invocation -> {
            Organization entity = invocation.getArgument(0);
            setField(entity, "id", id);
            return entity;
        });

        OrganizationResponse response = service.create(request(companyId));

        assertThat(response.id()).isEqualTo(id);
        assertThat(response.companyId()).isEqualTo(companyId);
        assertThat(response.code()).isEqualTo("HOSP");
        assertThat(response.name()).isEqualTo("Acme Hospital");
    }

    @Test
    void createThrowsConflictForDuplicateCompanyCode() throws Exception {
        UUID companyId = UUID.randomUUID();
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company(companyId)));
        when(repository.existsByCompanyIdAndCode(companyId, "HOSP")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request(companyId)))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("ORGANIZATION_CODE_ALREADY_EXISTS"));
    }

    @Test
    void createThrowsNotFoundWhenCompanyMissing() {
        UUID companyId = UUID.randomUUID();
        when(companyRepository.findById(companyId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(request(companyId)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("COMPANY_NOT_FOUND"));
        verify(repository, never()).save(any(Organization.class));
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
    void listUsesCompanyAndStatusFiltersWhenBothProvided() {
        UUID companyId = UUID.randomUUID();
        when(repository.findByCompanyIdAndStatus(any(UUID.class), any(String.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(companyId, "ACTIVE", 0, 20);

        verify(repository).findByCompanyIdAndStatus(any(UUID.class), any(String.class), any(Pageable.class));
    }

    @Test
    void listUsesCompanyFilterWhenStatusMissing() {
        UUID companyId = UUID.randomUUID();
        when(repository.findByCompanyId(any(UUID.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(companyId, null, 0, 20);

        verify(repository).findByCompanyId(any(UUID.class), any(Pageable.class));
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
