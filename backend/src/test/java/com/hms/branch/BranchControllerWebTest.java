package com.hms.branch;

import com.hms.common.exception.GlobalExceptionHandler;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class BranchControllerWebTest {

    @Mock
    private BranchService service;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new BranchController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listReturnsStandardEnvelopeAndEchoesRequestId() throws Exception {
        String requestId = UUID.randomUUID().toString();
        when(service.list(any(), any(), anyInt(), anyInt()))
                .thenReturn(PageResponse.of(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/branches")
                        .requestAttr(RequestIdFilter.REQUEST_ATTRIBUTE, requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.requestId").value(requestId));
    }

    @Test
    void createReturnsCreatedEnvelope() throws Exception {
        UUID id = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        when(service.create(any(BranchRequest.class)))
                .thenReturn(new BranchResponse(id, organizationId, "Main Branch", "MAIN", null, null,
                        null, null, null, null, null, null, null, "UTC", "ACTIVE", null, null));

        mockMvc.perform(post("/api/v1/branches")
                        .contentType("application/json")
                        .content("{\"organizationId\":\"" + organizationId + "\",\"name\":\"Main Branch\","
                                + "\"code\":\"MAIN\",\"timezone\":\"UTC\",\"status\":\"ACTIVE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(id.toString()))
                .andExpect(jsonPath("$.data.organizationId").value(organizationId.toString()));
    }

    @Test
    void missingBranchReturnsNotFoundWithDomainCode() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.get(id))
                .thenThrow(new ResourceNotFoundException("BRANCH_NOT_FOUND", "Branch not found"));

        mockMvc.perform(get("/api/v1/branches/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("BRANCH_NOT_FOUND"));
    }
}
