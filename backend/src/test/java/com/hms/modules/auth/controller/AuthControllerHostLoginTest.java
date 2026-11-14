package com.hms.modules.auth.controller;

import com.hms.common.exception.UnauthorizedException;
import com.hms.common.response.ApiErrorResponseWriter;
import com.hms.common.web.IpLocationService;
import com.hms.modules.audit.repository.LoginAuditLogRepository;
import com.hms.modules.auth.dto.request.LoginRequest;
import com.hms.modules.auth.dto.response.AuthResponse;
import com.hms.modules.auth.service.AuthService;
import com.hms.modules.auth.service.TenantHostResolver;
import com.hms.modules.auth.service.TenantHostResolver.HostResolution;
import com.hms.modules.auth.service.TenantHostResolver.HostType;
import com.hms.modules.user.repository.UserRepository;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerHostLoginTest {
    private AuthService authService;
    private TenantHostResolver resolver;
    private AuthController controller;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        authService = mock(AuthService.class);
        resolver = mock(TenantHostResolver.class);
        controller = new AuthController(authService, mock(AuthorizationService.class), resolver,
                mock(LoginAuditLogRepository.class), mock(UserRepository.class), mock(IpLocationService.class),
                mock(ApiErrorResponseWriter.class));
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void platformApexUsesPlatformOnlyAuthentication() {
        LoginRequest request = new LoginRequest("admin@example.test", "pw");
        MockHttpServletRequest servletRequest = request("hms.com");
        when(resolver.classify("hms.com")).thenReturn(new HostResolution(HostType.PLATFORM, "hms.com", null));
        when(authService.loginPlatform(eq(request), any(), any())).thenReturn(mock(AuthResponse.class));

        controller.login(request, servletRequest, null);

        verify(authService).loginPlatform(eq(request), any(), any());
        verify(authService, never()).login(eq(request), any(), any(), any());
    }

    @Test
    void tenantHostUsesResolvedOrganization() {
        var organizationId = java.util.UUID.randomUUID();
        LoginRequest request = new LoginRequest("owner@example.test", "pw");
        MockHttpServletRequest servletRequest = request("citycare.hms.com");
        when(resolver.classify("citycare.hms.com"))
                .thenReturn(new HostResolution(HostType.TENANT, "citycare.hms.com", organizationId));
        when(resolver.requireKnownOrganizationForLogin("citycare.hms.com")).thenReturn(organizationId);
        when(authService.login(eq(request), eq(organizationId), any(), any())).thenReturn(mock(AuthResponse.class));

        controller.login(request, servletRequest, null);

        verify(authService).login(eq(request), eq(organizationId), any(), any());
        verify(authService, never()).loginPlatform(any(), any(), any());
    }

    @Test
    void unknownHostCannotFallThroughToPlatformLogin() {
        LoginRequest request = new LoginRequest("owner@example.test", "pw");
        MockHttpServletRequest servletRequest = request("unknown.hms.com");
        when(resolver.classify("unknown.hms.com"))
                .thenReturn(new HostResolution(HostType.UNKNOWN, "unknown.hms.com", null));
        when(resolver.requireKnownOrganizationForLogin("unknown.hms.com")).thenReturn(null);

        assertThatThrownBy(() -> controller.login(request, servletRequest, null))
                .isInstanceOf(UnauthorizedException.class);
        verifyNoInteractions(authService);
    }

    @Test
    void refreshPassesRequestHostnameWithoutRequiringAnAccessBearerToken() {
        var request = new com.hms.modules.auth.dto.request.RefreshRequest("opaque-refresh-token");
        MockHttpServletRequest servletRequest = request("citycare.hms.com");
        when(authService.refresh(request, "citycare.hms.com")).thenReturn(mock(AuthResponse.class));

        controller.refresh(request, servletRequest, null);

        verify(authService).refresh(request, "citycare.hms.com");
        org.assertj.core.api.Assertions.assertThat(servletRequest.getHeader("Authorization")).isNull();
    }

    @Test
    void refreshHttpEndpointPassesHostWithoutBearerAuthorization() throws Exception {
        var request = new com.hms.modules.auth.dto.request.RefreshRequest("opaque-refresh-token");
        when(authService.refresh(request, "citycare.hms.com")).thenReturn(mock(AuthResponse.class));

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .header("Host", "citycare.hms.com")
                        .contentType("application/json")
                        .content("{\"refreshToken\":\"opaque-refresh-token\"}"))
                .andExpect(status().isOk());

        verify(authService).refresh(request, "citycare.hms.com");
    }

    private static MockHttpServletRequest request(String host) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServerName(host);
        return request;
    }
}
