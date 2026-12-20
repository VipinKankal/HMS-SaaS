package com.hms.modules.organization;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.organization.dto.request.HospitalSettingRequest;
import com.hms.modules.organization.dto.response.HospitalSettingResponse;
import com.hms.modules.organization.entity.HospitalSetting;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.HospitalSettingRepository;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.organization.service.HospitalSettingService;

@ExtendWith(MockitoExtension.class)
class HospitalSettingServiceTest {
    @Mock
    private com.hms.security.TenantAdministrationAccessService access;

    @Mock
    private HospitalSettingRepository repository;

    @Mock
    private OrganizationRepository organizationRepository;

    @InjectMocks
    private HospitalSettingService service;

    private static HospitalSettingRequest request() {
        return new HospitalSettingRequest("Acme Hospital", "Acme Hospital Pvt Ltd", "https://logo.test",
                "en", "Asia/Kolkata", "INR", "dd-MM-yyyy", "HH:mm", 120);
    }

    @Test
    void updateCreatesSingletonWhenAbsent() throws Exception {
        UUID organizationId = UUID.randomUUID();
        when(organizationRepository.existsById(organizationId)).thenReturn(true);
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization()));
        when(repository.findByOrganizationId(organizationId)).thenReturn(Optional.empty());
        when(repository.save(any(HospitalSetting.class))).thenAnswer(invocation -> {
            HospitalSetting entity = invocation.getArgument(0);
            setField(entity, "id", UUID.randomUUID());
            return entity;
        });

        HospitalSettingResponse response = service.update(organizationId, request());

        assertThat(response.id()).isNotNull();
        assertThat(response.organizationId()).isEqualTo(organizationId);
        assertThat(response.hospitalName()).isEqualTo("Acme Hospital");
        assertThat(response.ipdPartialGraceMinutes()).isEqualTo(120);
        assertThat(response.createdAt()).isNotNull();
        assertThat(response.updatedAt()).isNotNull();
    }

    @Test
    void updateMutatesExistingSingleton() {
        UUID organizationId = UUID.randomUUID();
        HospitalSetting existing = new HospitalSetting();
        existing.setOrganizationId(organizationId);
        when(organizationRepository.existsById(organizationId)).thenReturn(true);
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization()));
        when(repository.findByOrganizationId(organizationId)).thenReturn(Optional.of(existing));
        when(repository.save(any(HospitalSetting.class))).thenAnswer(invocation -> invocation.getArgument(0));

        HospitalSettingResponse response = service.update(organizationId, request());

        assertThat(response.hospitalName()).isEqualTo("Acme Hospital");
        assertThat(response.updatedAt()).isNotNull();
    }

    @Test
    void getThrowsNotFoundWhenSettingMissing() {
        UUID organizationId = UUID.randomUUID();
        when(organizationRepository.existsById(organizationId)).thenReturn(true);
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization()));
        when(repository.findByOrganizationId(organizationId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(organizationId))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("HOSPITAL_SETTING_NOT_FOUND"));
    }

    @Test
    void getThrowsNotFoundWhenOrganizationMissing() {
        UUID organizationId = UUID.randomUUID();
        when(organizationRepository.existsById(organizationId)).thenReturn(false);

        assertThatThrownBy(() -> service.get(organizationId))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("ORGANIZATION_NOT_FOUND"));
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static Organization organization() {
        Organization organization = new Organization();
        organization.setName("Acme Hospital");
        organization.setTimezone("Asia/Kolkata");
        organization.setCurrencyCode("INR");
        return organization;
    }
}
