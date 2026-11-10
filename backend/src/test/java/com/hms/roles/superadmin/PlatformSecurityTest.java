package com.hms.roles.superadmin;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.hms.common.exception.AuthorizationException;
import com.hms.security.AuthenticatedUser;
import com.hms.security.AuthorizationService;
import com.hms.security.PlatformAccessService;
class PlatformSecurityTest {
    final PlatformAccessService access=new PlatformAccessService(new AuthorizationService(),mock(com.hms.modules.organization.repository.OrganizationRepository.class),mock(com.hms.modules.branch.repository.BranchRepository.class));
    void authenticate(String role) {
        var user=new AuthenticatedUser(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),Set.of(role),Set.of(),0L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user,null,List.of()));
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    @Test void hospitalRoleCannotManagePlatformSubscriptions() {
        authenticate("HOSPITAL_ADMIN"); assertThatThrownBy(access::requireAdministrator).isInstanceOf(AuthorizationException.class);
    }
    @Test void superAdminCanManageOrganizations() {
        authenticate("SUPER_ADMIN"); assertThat(access.currentOrganizationOrNull()).isNull();
    }
}
