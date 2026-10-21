package com.hms.modules.organization;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.lang.reflect.Field;
import java.time.LocalDate;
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
import com.hms.common.response.PageResponse;
import com.hms.modules.organization.dto.request.HolidayRequest;
import com.hms.modules.organization.dto.response.HolidayResponse;
import com.hms.modules.organization.entity.Holiday;
import com.hms.modules.organization.repository.HolidayRepository;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.organization.service.HolidayService;
@ExtendWith(MockitoExtension.class)
class HolidayServiceTest {
    @Mock private com.hms.security.AuthorizationService authorization;

    @Mock
    private HolidayRepository repository;

    @Mock
    private OrganizationRepository organizationRepository;

    @InjectMocks
    private HolidayService service;

    private static HolidayRequest request(UUID organizationId) {
        return new HolidayRequest(organizationId, null, LocalDate.of(2026, 1, 26),
                "Republic Day", "National holiday", "ACTIVE");
    }

    @Test
    void createValidatesOrganizationAndPersistsHoliday() throws Exception {
        UUID organizationId = UUID.randomUUID();
        when(organizationRepository.existsById(organizationId)).thenReturn(true);
        when(repository.save(any(Holiday.class))).thenAnswer(invocation -> {
            Holiday entity = invocation.getArgument(0);
            setField(entity, "id", UUID.randomUUID());
            return entity;
        });

        HolidayResponse response = service.create(request(organizationId));

        assertThat(response.id()).isNotNull();
        assertThat(response.organizationId()).isEqualTo(organizationId);
        assertThat(response.name()).isEqualTo("Republic Day");
        assertThat(response.holidayDate()).isEqualTo(LocalDate.of(2026, 1, 26));
    }

    @Test
    void createThrowsNotFoundWhenOrganizationMissing() {
        UUID organizationId = UUID.randomUUID();
        when(organizationRepository.existsById(organizationId)).thenReturn(false);

        assertThatThrownBy(() -> service.create(request(organizationId)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("ORGANIZATION_NOT_FOUND"));
    }

    @Test
    void getThrowsNotFoundWhenEntityMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("HOLIDAY_NOT_FOUND"));
    }

    @Test
    void listFiltersByOrganizationAndYearWhenProvided() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(authorization.requireBranchId()).thenReturn(branchId);
        when(repository.search(
                eq(organizationId), eq(branchId), any(LocalDate.class), any(LocalDate.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        PageResponse<HolidayResponse> response = service.list(organizationId, 2026, 0, 20);

        assertThat(response.content()).isEmpty();
        verify(repository).search(
                eq(organizationId), eq(branchId), any(LocalDate.class), any(LocalDate.class), any(Pageable.class));
    }

    @Test
    void deleteThrowsNotFoundWhenEntityMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(id))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
