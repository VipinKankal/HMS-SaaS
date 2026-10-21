package com.hms.organization;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import java.time.LocalDate;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.security.AuthenticatedUser;
import com.hms.common.security.AuthorizationService;
import com.hms.organization.dto.request.HolidayRequest;
import com.hms.organization.entity.Holiday;
import com.hms.organization.repository.HolidayRepository;
import com.hms.organization.repository.OrganizationRepository;
import com.hms.organization.service.HolidayService;
class HolidaySecurityTest {
    final UUID organization = UUID.randomUUID(), branch = UUID.randomUUID();
    final HolidayRepository repository = mock(HolidayRepository.class);
    final OrganizationRepository organizations = mock(OrganizationRepository.class);
    final HolidayService service = new HolidayService(repository, organizations, new AuthorizationService());

    void authenticate(String... permissions) {
        var user = new AuthenticatedUser(UUID.randomUUID(), UUID.randomUUID(), organization, branch,
                Set.of("HOSPITAL_ADMIN"), Set.of(permissions), 0L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    @Test void foreignOrganizationFilterIsRejectedBeforeQuery() {
        authenticate("ORGANIZATION_VIEW");
        assertThatThrownBy(() -> service.list(UUID.randomUUID(), 2026, 0, 20)).isInstanceOf(AuthorizationException.class);
        verifyNoInteractions(repository);
    }
    @Test void foreignBranchHolidayIsHidden() {
        authenticate("ORGANIZATION_VIEW");
        Holiday holiday = new Holiday();
        holiday.setOrganizationId(organization);
        holiday.setBranchId(UUID.randomUUID());
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.of(holiday));
        assertThatThrownBy(() -> service.get(id)).isInstanceOf(ResourceNotFoundException.class);
    }
    @Test void mutationRequiresPermissionBeforeLookingUpOrganization() {
        authenticate("ORGANIZATION_VIEW");
        var request = new HolidayRequest(organization, branch, LocalDate.now(), "Holiday", null, "ACTIVE");
        assertThatThrownBy(() -> service.create(request)).isInstanceOf(AuthorizationException.class);
        verifyNoInteractions(repository, organizations);
    }
}
