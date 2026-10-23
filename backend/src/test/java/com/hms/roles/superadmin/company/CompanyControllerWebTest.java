package com.hms.roles.superadmin.company;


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
import com.hms.roles.superadmin.company.controller.CompanyController;
import com.hms.roles.superadmin.company.dto.CompanyRequest;
import com.hms.roles.superadmin.company.dto.CompanyStatusRequest;
import com.hms.roles.superadmin.company.dto.CompanyResponse;
import com.hms.roles.superadmin.company.service.CompanyService;
@ExtendWith(MockitoExtension.class)
class CompanyControllerWebTest {

    @Mock
    private CompanyService service;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new CompanyController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listReturnsStandardEnvelopeAndEchoesRequestId() throws Exception {
        String requestId = UUID.randomUUID().toString();
        when(service.list(any(), anyInt(), anyInt()))
                .thenReturn(PageResponse.of(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/companies")
                        .requestAttr(RequestIdFilter.REQUEST_ATTRIBUTE, requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.requestId").value(requestId));
    }

    @Test
    void createReturnsCreatedEnvelope() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.create(any(CompanyRequest.class)))
                .thenReturn(new CompanyResponse(id, "Acme", null, "ACME", "a@b.test", null, null,
                        null, null, null, null, null, null, "UTC", "INR", "ACTIVE", null, null));

        mockMvc.perform(post("/api/v1/companies")
                        .contentType("application/json")
                        .content("{\"name\":\"Acme\",\"code\":\"ACME\",\"email\":\"a@b.test\","
                                + "\"timezone\":\"UTC\",\"currencyCode\":\"INR\",\"status\":\"ACTIVE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(id.toString()))
                .andExpect(jsonPath("$.data.code").value("ACME"));
    }

    @Test
    void createDuplicateCodeReturnsConflict() throws Exception {
        when(service.create(any(CompanyRequest.class)))
                .thenThrow(new ConflictException("COMPANY_CODE_ALREADY_EXISTS", "Company code already exists"));

        mockMvc.perform(post("/api/v1/companies")
                        .contentType("application/json")
                        .content("{\"name\":\"Acme\",\"code\":\"ACME\",\"email\":\"a@b.test\","
                                + "\"timezone\":\"UTC\",\"currencyCode\":\"INR\",\"status\":\"ACTIVE\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("COMPANY_CODE_ALREADY_EXISTS"));
    }

    @Test
    void createWithBlankNameReturnsValidationError() throws Exception {
        mockMvc.perform(post("/api/v1/companies")
                        .contentType("application/json")
                        .content("{\"name\":\"  \",\"code\":\"ACME\",\"email\":\"a@b.test\","
                                + "\"timezone\":\"UTC\",\"currencyCode\":\"INR\",\"status\":\"ACTIVE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void changeStatusReturnsUpdatedEnvelope() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.changeStatus(eq(id), any(CompanyStatusRequest.class)))
                .thenReturn(new CompanyResponse(id, "Acme", null, "ACME", "a@b.test", null, null,
                        null, null, null, null, null, null, "UTC", "INR", "INACTIVE", null, null));

        mockMvc.perform(patch("/api/v1/companies/{id}/status", id)
                        .contentType("application/json")
                        .content("{\"status\":\"inactive\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(id.toString()))
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
    }

    @Test
    void changeStatusWithBlankStatusReturnsValidationError() throws Exception {
        mockMvc.perform(patch("/api/v1/companies/{id}/status", UUID.randomUUID())
                        .contentType("application/json")
                        .content("{\"status\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }
}
