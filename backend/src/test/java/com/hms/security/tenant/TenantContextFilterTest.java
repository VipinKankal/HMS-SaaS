package com.hms.security.tenant;


import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.hms.security.AuthenticatedUser;
import com.hms.security.HmsAuthenticationToken;
import com.hms.modules.auth.service.TenantHostResolver;
import com.hms.modules.auth.service.TenantHostResolver.HostResolution;
import com.hms.modules.auth.service.TenantHostResolver.HostType;
class TenantContextFilterTest {
    @AfterEach void cleanup() { SecurityContextHolder.clearContext(); TenantContextHolder.clear(); MDC.clear(); }

    @Test void bindsTrustedIdentityAndClearsEvenOnFailure() {
        AuthenticatedUser user = new AuthenticatedUser(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), Set.of("DOCTOR"), Set.of("OPD_VIEW"), 1);
        SecurityContextHolder.getContext().setAuthentication(new HmsAuthenticationToken(user, List.of(), null));
        MDC.put("requestId", "preserved-request-id");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Organization-Id", UUID.randomUUID().toString());
        assertThatThrownBy(() -> new TenantContextFilter().doFilter(request, new MockHttpServletResponse(), (req, res) -> {
            assertThat(TenantContextHolder.require()).isEqualTo(user.tenant());
            assertThat(MDC.get("organizationId")).isEqualTo(user.organizationId().toString());
            throw new ServletException("test failure");
        })).isInstanceOf(ServletException.class);
        assertThat(TenantContextHolder.current()).isEmpty();
        assertThat(MDC.get("organizationId")).isNull();
        assertThat(MDC.get("requestId")).isEqualTo("preserved-request-id");
    }

    @Test void anonymousRequestCannotInheritPreviousTenant() throws Exception {
        TenantContextHolder.set(new TenantContext(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));
        new TenantContextFilter().doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), (req, res) ->
                assertThat(TenantContextHolder.current()).isEmpty());
        assertThat(TenantContextHolder.current()).isEmpty();
    }

    @Test void rejectsTenantIdentityOnPlatformApex() throws Exception {
        UUID organizationId = UUID.randomUUID();
        authenticate(new AuthenticatedUser(UUID.randomUUID(), organizationId, null,
                Set.of("HOSPITAL_OWNER"), Set.of(), 1));
        TenantHostResolver resolver = mock(TenantHostResolver.class);
        when(resolver.classify("hms.com")).thenReturn(new HostResolution(HostType.PLATFORM, "hms.com", null));
        MockHttpServletResponse response = invoke(resolver, "hms.com");
        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test void rejectsTenantIdentityOnAnotherHospitalHost() throws Exception {
        UUID organizationId = UUID.randomUUID();
        authenticate(new AuthenticatedUser(UUID.randomUUID(), organizationId, null,
                Set.of("HOSPITAL_OWNER"), Set.of(), 1));
        TenantHostResolver resolver = mock(TenantHostResolver.class);
        when(resolver.classify("apollo.hms.com"))
                .thenReturn(new HostResolution(HostType.TENANT, "apollo.hms.com", UUID.randomUUID()));
        assertThat(invoke(resolver, "apollo.hms.com").getStatus()).isEqualTo(403);
    }

    @Test void rejectsPlatformSuperAdminOnHospitalHostAndAllowsOnApex() throws Exception {
        authenticate(new AuthenticatedUser(UUID.randomUUID(), null, null,
                Set.of("SUPER_ADMIN"), Set.of(), 1));
        TenantHostResolver resolver = mock(TenantHostResolver.class);
        when(resolver.classify("citycare.hms.com"))
                .thenReturn(new HostResolution(HostType.TENANT, "citycare.hms.com", UUID.randomUUID()));
        assertThat(invoke(resolver, "citycare.hms.com").getStatus()).isEqualTo(403);
        when(resolver.classify("hms.com")).thenReturn(new HostResolution(HostType.PLATFORM, "hms.com", null));
        assertThat(invoke(resolver, "hms.com").getStatus()).isEqualTo(200);
    }

    @Test void allowsTenantIdentityOnMatchingHospitalHost() throws Exception {
        UUID organizationId = UUID.randomUUID();
        authenticate(new AuthenticatedUser(UUID.randomUUID(), organizationId, null,
                Set.of("HOSPITAL_OWNER"), Set.of(), 1));
        TenantHostResolver resolver = mock(TenantHostResolver.class);
        when(resolver.classify("citycare.hms.com"))
                .thenReturn(new HostResolution(HostType.TENANT, "citycare.hms.com", organizationId));
        assertThat(invoke(resolver, "citycare.hms.com").getStatus()).isEqualTo(200);
    }

    private static void authenticate(AuthenticatedUser user) {
        SecurityContextHolder.getContext().setAuthentication(new HmsAuthenticationToken(user, List.of(), null));
    }

    private static MockHttpServletResponse invoke(TenantHostResolver resolver, String host) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServerName(host);
        MockHttpServletResponse response = new MockHttpServletResponse();
        new TenantContextFilter(resolver).doFilter(request, response, (req, res) -> { });
        return response;
    }
}
