package com.hms.roles.superadmin.plans;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.roles.superadmin.company.entity.Company;
import com.hms.roles.superadmin.company.repository.CompanyRepository;
import com.hms.roles.superadmin.plans.dto.PlanRequest;
import com.hms.roles.superadmin.plans.dto.PlanResponse;
import com.hms.roles.superadmin.plans.entity.Plan;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
import com.hms.roles.superadmin.plans.service.PlanService;
@ExtendWith(MockitoExtension.class)
class PlanServiceTest {
    @Mock private com.hms.security.PlatformAccessService access;

    @Mock
    private PlanRepository repository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private com.hms.roles.superadmin.features.repository.FeatureRepository featureRepository;

    @Mock
    private com.hms.modules.subscription.repository.SubscriptionRepository subscriptionRepository;

    @Mock
    private JdbcTemplate jdbcTemplate;

    @InjectMocks
    private PlanService service;

    @Test
    void createPersistsPlanAndSnapshotsCompany() throws Exception {
        UUID companyId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company(companyId)));
        when(jdbcTemplate.queryForObject("select nextval('plan_code_seq')", Long.class)).thenReturn(1L);
        when(repository.save(any(Plan.class))).thenAnswer(invocation -> {
            Plan entity = invocation.getArgument(0);
            setField(entity, "id", id);
            return entity;
        });

        PlanResponse response = service.create(new PlanRequest(
                companyId, "Basic", "BASIC", "Standard plan", "MONTHLY",
                new BigDecimal("49.0000"), "USD", 14, 1000, 25, "ACTIVE"));

        assertThat(response.id()).isEqualTo(id);
        assertThat(response.companyId()).isEqualTo(companyId);
        assertThat(response.name()).isEqualTo("Basic");
        assertThat(response.code()).isEqualTo("HMS-0001");
        assertThat(response.billingCycle()).isEqualTo("MONTHLY");
        assertThat(response.price()).isEqualByComparingTo("49.0000");
        assertThat(response.currencyCode()).isEqualTo("USD");
        assertThat(response.trialDays()).isEqualTo(14);
        assertThat(response.monthlyVisitLimit()).isEqualTo(1000);
        assertThat(response.userLimit()).isEqualTo(25);
        assertThat(response.status()).isEqualTo("ACTIVE");
        verify(repository).save(any(Plan.class));
    }

    @Test
    void createGeneratesServerOwnedCode() throws Exception {
        UUID companyId = UUID.randomUUID();
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company(companyId)));
        when(jdbcTemplate.queryForObject("select nextval('plan_code_seq')", Long.class)).thenReturn(2L);
        when(repository.save(any(Plan.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PlanResponse response = service.create(new PlanRequest(
                companyId, "Basic", "BASIC", null, "MONTHLY",
                new BigDecimal("49.0000"), "USD", 14, null, null, "ACTIVE"));

        assertThat(response.code()).isEqualTo("HMS-0002");
    }

    @Test
    void getThrowsResourceNotFoundWhenPlanMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("PLAN_NOT_FOUND"));
    }

    @Test
    void listUsesCompanyAndStatusFilterWhenProvided() {
        UUID companyId = UUID.randomUUID();
        when(repository.findByCompanyIdAndStatus(eq(companyId), eq("ACTIVE"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(companyId, "ACTIVE", 0, 20);

        verify(repository).findByCompanyIdAndStatus(eq(companyId), eq("ACTIVE"), any(Pageable.class));
    }

    private static Company company(UUID id) throws Exception {
        Company company = new Company();
        setField(company, "id", id);
        return company;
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
