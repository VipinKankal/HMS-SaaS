package com.hms.modules.organization;


import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hms.common.exception.ConflictException;
import com.hms.common.exception.GlobalExceptionHandler;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.organization.controller.OrganizationController;
import com.hms.modules.organization.dto.request.OrganizationRequest;
import com.hms.modules.organization.dto.request.OrganizationStatusRequest;
import com.hms.modules.organization.dto.response.OrganizationResponse;
import com.hms.modules.organization.service.HospitalPermanentDeletionService;
import com.hms.modules.organization.service.OrganizationService;
@ExtendWith(MockitoExtension.class)
class OrganizationControllerWebTest {

    @Mock
    private OrganizationService service;

    @Mock
    private HospitalPermanentDeletionService permanentDeletionService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new OrganizationController(service, permanentDeletionService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listReturnsStandardEnvelopeAndEchoesRequestId() throws Exception {
        String requestId = UUID.randomUUID().toString();
        when(service.list(any(), any(), anyInt(), anyInt()))
                .thenReturn(PageResponse.of(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/organizations")
                        .requestAttr(RequestIdFilter.REQUEST_ATTRIBUTE, requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.requestId").value(requestId));
    }

    @Test
    void createReturnsCreatedEnvelope() throws Exception {
        UUID id = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        when(service.create(any(OrganizationRequest.class)))
                .thenReturn(new OrganizationResponse(id, companyId, "Acme Hospital", null, "HOSP", null,
                        "h@a.test", null, null, null, null, null, null, null, "UTC", "INR", "ACTIVE", null, null));

        mockMvc.perform(post("/api/v1/organizations")
                        .contentType("application/json")
                        .content("{\"companyId\":\"" + companyId + "\",\"name\":\"Acme Hospital\","
                                + "\"code\":\"HOSP\",\"email\":\"h@a.test\",\"timezone\":\"UTC\","
                                + "\"currencyCode\":\"INR\",\"status\":\"ACTIVE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(id.toString()))
                .andExpect(jsonPath("$.data.companyId").value(companyId.toString()));
    }

    @Test
    void createDuplicateCodeReturnsConflict() throws Exception {
        UUID companyId = UUID.randomUUID();
        when(service.create(any(OrganizationRequest.class)))
                .thenThrow(new ConflictException("ORGANIZATION_CODE_ALREADY_EXISTS",
                        "Organization code already exists for this company"));

        mockMvc.perform(post("/api/v1/organizations")
                        .contentType("application/json")
                        .content("{\"companyId\":\"" + companyId + "\",\"name\":\"Acme Hospital\","
                                + "\"code\":\"HOSP\",\"email\":\"h@a.test\",\"timezone\":\"UTC\","
                                + "\"currencyCode\":\"INR\",\"status\":\"ACTIVE\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("ORGANIZATION_CODE_ALREADY_EXISTS"));
    }

    @Test
    void changeStatusReturnsUpdatedEnvelope() throws Exception {
        UUID id = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        when(service.changeStatus(eq(id), any(OrganizationStatusRequest.class)))
                .thenReturn(new OrganizationResponse(id, companyId, "Acme Hospital", null, "HOSP", null,
                        "h@a.test", null, null, null, null, null, null, null, "UTC", "INR", "INACTIVE", null, null));

        mockMvc.perform(patch("/api/v1/organizations/{id}/status", id)
                        .contentType("application/json")
                        .content("{\"status\":\"inactive\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(id.toString()))
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
    }

    @Test
    void changeStatusWithBlankStatusReturnsValidationError() throws Exception {
        mockMvc.perform(patch("/api/v1/organizations/{id}/status", UUID.randomUUID())
                        .contentType("application/json")
                        .content("{\"status\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }
}
