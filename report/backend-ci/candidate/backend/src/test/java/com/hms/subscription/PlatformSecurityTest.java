package com.hms.modules.subscription;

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
    final UUID company=UUID.randomUUID();
    final PlatformAccessService access=new PlatformAccessService(new AuthorizationService(),mock(com.hms.modules.organization.repository.OrganizationRepository.class),mock(com.hms.modules.branch.repository.BranchRepository.class));
    void authenticate(String role) {
        var user=new AuthenticatedUser(UUID.randomUUID(),company,UUID.randomUUID(),UUID.randomUUID(),Set.of(role),Set.of(),0L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user,null,List.of()));
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    @Test void hospitalRoleCannotManagePlatformSubscriptions() {
        authenticate("HOSPITAL_ADMIN"); assertThatThrownBy(access::requireAdministrator).isInstanceOf(AuthorizationException.class);
    }
    @Test void companyAdminCannotAccessForeignCompanyOrGlobalFeatures() {
        authenticate("COMPANY_ADMIN");
        assertThatThrownBy(access::currentCompanyOrAll).isInstanceOf(AuthorizationException.class);
        assertThatThrownBy(() -> access.requireCompany(company)).isInstanceOf(AuthorizationException.class);
        assertThatThrownBy(access::requireSuperAdministrator).isInstanceOf(AuthorizationException.class);
    }
    @Test void superAdminCanManageCompanies() {
        authenticate("SUPER_ADMIN"); assertThat(access.currentCompanyOrAll()).isNull(); access.requireCompany(UUID.randomUUID());
    }
}
