package com.hms.roles.hospitalowner.dashboard;

import com.hms.common.exception.GlobalExceptionHandler;
import com.hms.roles.hospitalowner.dashboard.controller.OwnerDashboardController;
import com.hms.roles.hospitalowner.dashboard.dto.OwnerOrganizationResponse;
import com.hms.roles.hospitalowner.dashboard.dto.OwnerOrganizationUpdateRequest;
import com.hms.roles.hospitalowner.dashboard.service.OwnerDashboardService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class OwnerDashboardControllerWebTest {
    @Mock private OwnerDashboardService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new OwnerDashboardController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void updateOrganizationReturnsUpdatedOrganization() throws Exception {
        UUID organizationId = UUID.randomUUID();
        when(service.updateOrganization(any(OwnerOrganizationUpdateRequest.class))).thenReturn(new OwnerOrganizationResponse(
                organizationId, "Aarogya", "AAROGYA", "owner@example.com", "ACTIVE", "INR", "Asia/Kolkata",
                "Owner", "owner@example.com", 1, 1, "ORGANIZATION", "Aarogya Group", null));

        mockMvc.perform(put("/api/v1/owner/organization")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Aarogya\",\"email\":\"owner@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.organizationId").value(organizationId.toString()))
                .andExpect(jsonPath("$.data.organizationEmail").value("owner@example.com"));
    }

    @Test
    void updateOrganizationRejectsInvalidContactDetails() throws Exception {
        mockMvc.perform(put("/api/v1/owner/organization")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"   \",\"email\":\"invalid\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        verify(service, never()).updateOrganization(any());
    }
}
