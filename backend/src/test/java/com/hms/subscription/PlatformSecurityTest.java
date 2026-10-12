package com.hms.subscription;

import com.hms.common.security.*;
import com.hms.common.exception.AuthorizationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class PlatformSecurityTest {
    final UUID company=UUID.randomUUID();
    final PlatformAccessService access=new PlatformAccessService(new AuthorizationService(),mock(com.hms.organization.OrganizationRepository.class),mock(com.hms.branch.BranchRepository.class));
    void authenticate(String role) {
        var user=new AuthenticatedUser(UUID.randomUUID(),company,UUID.randomUUID(),UUID.randomUUID(),Set.of(role),Set.of(),0L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user,null,List.of()));
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    @Test void hospitalRoleCannotManagePlatformSubscriptions() {
        authenticate("HOSPITAL_ADMIN"); assertThatThrownBy(access::requireAdministrator).isInstanceOf(AuthorizationException.class);
    }
    @Test void companyAdminCannotAccessForeignCompanyOrGlobalFeatures() {
        authenticate("COMPANY_ADMIN"); assertThat(access.currentCompanyOrAll()).isEqualTo(company);
        assertThatThrownBy(() -> access.requireCompany(UUID.randomUUID())).isInstanceOf(AuthorizationException.class);
        assertThatThrownBy(access::requireSuperAdministrator).isInstanceOf(AuthorizationException.class);
    }
    @Test void superAdminCanManageCompanies() {
        authenticate("SUPER_ADMIN"); assertThat(access.currentCompanyOrAll()).isNull(); access.requireCompany(UUID.randomUUID());
    }
}
