package com.hms.modules.patientportal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hms.common.exception.GlobalExceptionHandler;
import com.hms.common.exception.UnauthorizedException;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.patientportal.controller.PatientPortalController;
import com.hms.modules.patientportal.dto.request.PatientPortalLoginRequest;
import com.hms.modules.patientportal.dto.response.PortalLoginResponse;
import com.hms.modules.patientportal.entity.PortalSession;
import com.hms.modules.patientportal.service.PatientPortalAuthService;
import com.hms.modules.patientportal.service.PatientPortalService;
@ExtendWith(MockitoExtension.class)
class PatientPortalControllerWebTest {

    @Mock
    private PatientPortalAuthService authService;
    @Mock
    private PatientPortalService portalService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new PatientPortalController(authService, portalService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void loginDoesNotRequireAuthorizationHeader() throws Exception {
        UUID patientId = UUID.randomUUID();
        Instant expiresAt = Instant.now().plusSeconds(3600);
        when(authService.login(any(PatientPortalLoginRequest.class)))
                .thenReturn(new PortalLoginResponse("token-abc", expiresAt, UUID.randomUUID(), patientId));

        mockMvc.perform(post("/api/v1/portal/auth/login")
                        .contentType("application/json")
                        .content("{\"identifier\":\"patient@example.com\",\"password\":\"secret\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.token").value("token-abc"))
                .andExpect(jsonPath("$.data.patientId").value(patientId.toString()));
    }

    @Test
    void profileRejectsMissingSessionWithUnauthorized() throws Exception {
        when(authService.requireSession(any())).thenThrow(
                new UnauthorizedException("PORTAL_SESSION_REQUIRED", "Portal session is required"));

        mockMvc.perform(get("/api/v1/portal/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("PORTAL_SESSION_REQUIRED"));
    }

    @Test
    void profileReturnsDataForResolvedSession() throws Exception {
        UUID patientId = UUID.randomUUID();
        PortalSession portal = new PortalSession("token-abc", UUID.randomUUID(), patientId, UUID.randomUUID());
        when(authService.requireSession(any())).thenReturn(portal);
        when(portalService.profile(portal)).thenReturn(new PortalViews.Profile(
                patientId, "HMS-0001", "Asha", null, "Kumar", "1990-01-01", "ACTIVE"));

        mockMvc.perform(get("/api/v1/portal/me").header("Authorization", "Bearer token-abc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.uhid").value("HMS-0001"))
                .andExpect(jsonPath("$.data.firstName").value("Asha"));
    }

    @Test
    void appointmentsReturnsEnvelopeAndEchoesRequestId() throws Exception {
        String requestId = UUID.randomUUID().toString();
        UUID patientId = UUID.randomUUID();
        PortalSession portal = new PortalSession("token-abc", UUID.randomUUID(), patientId, UUID.randomUUID());
        when(authService.requireSession(any())).thenReturn(portal);
        when(portalService.appointments(portal, 0, 20))
                .thenReturn(PageResponse.of(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/portal/appointments")
                        .header("Authorization", "Bearer token-abc")
                        .requestAttr(RequestIdFilter.REQUEST_ATTRIBUTE, requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.requestId").value(requestId));
    }
}