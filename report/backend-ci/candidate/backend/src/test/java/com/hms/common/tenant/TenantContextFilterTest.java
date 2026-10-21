package com.hms.common.tenant;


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

import com.hms.common.security.AuthenticatedUser;
import com.hms.common.security.HmsAuthenticationToken;
class TenantContextFilterTest {
    @AfterEach void cleanup() { SecurityContextHolder.clearContext(); TenantContextHolder.clear(); MDC.clear(); }

    @Test void bindsTrustedIdentityAndClearsEvenOnFailure() {
        AuthenticatedUser user = new AuthenticatedUser(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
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
        TenantContextHolder.set(new TenantContext(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));
        new TenantContextFilter().doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), (req, res) ->
                assertThat(TenantContextHolder.current()).isEmpty());
        assertThat(TenantContextHolder.current()).isEmpty();
    }
}
