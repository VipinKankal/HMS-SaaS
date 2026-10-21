package com.hms.modules.master;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.GlobalExceptionHandler;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.master.controller.DepartmentController;
import com.hms.modules.master.controller.ServiceMasterController;
import com.hms.modules.master.dto.request.DepartmentRequest;
import com.hms.modules.master.dto.response.DepartmentResponse;
import com.hms.modules.master.service.DepartmentService;
import com.hms.modules.master.service.ServiceMasterService;
@ExtendWith(MockitoExtension.class)
class MasterTenantControllerWebTest {

    @Mock
    private ServiceMasterService serviceMasterService;

    @Mock
    private DepartmentService departmentService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new ServiceMasterController(serviceMasterService),
                        new DepartmentController(departmentService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void serviceMasterListReturnsStandardEnvelopeAndEchoesRequestId() throws Exception {
        String requestId = UUID.randomUUID().toString();
        when(serviceMasterService.list(any(), any(), anyInt(), anyInt()))
                .thenReturn(PageResponse.of(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/service-masters")
                        .requestAttr(RequestIdFilter.REQUEST_ATTRIBUTE, requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.requestId").value(requestId));
    }

    @Test
    void departmentListReturnsStandardEnvelope() throws Exception {
        UUID branchId = UUID.randomUUID();
        when(departmentService.list(any(), any(), anyInt(), anyInt()))
                .thenReturn(PageResponse.of(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/departments").param("branchId", branchId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    void departmentListWithoutBranchIdReturnsBadRequest() throws Exception {
        when(departmentService.list(any(), any(), anyInt(), anyInt()))
                .thenThrow(new BusinessValidationException("BRANCH_ID_REQUIRED",
                        "The branchId query parameter is required"));

        mockMvc.perform(get("/api/v1/departments"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("BRANCH_ID_REQUIRED"));
    }

    @Test
    void createDepartmentReturnsCreatedEnvelope() throws Exception {
        UUID id = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(departmentService.create(any(DepartmentRequest.class)))
                .thenReturn(new DepartmentResponse(id, organizationId, branchId,
                        "Cardiology", "CARD", null, "ACTIVE", null, null));

        mockMvc.perform(post("/api/v1/departments")
                        .contentType("application/json")
                        .content("{\"name\":\"Cardiology\",\"code\":\"CARD\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(id.toString()))
                .andExpect(jsonPath("$.data.code").value("CARD"));
    }

    @Test
    void duplicateDepartmentReturnsConflictWithDomainCode() throws Exception {
        when(departmentService.create(any(DepartmentRequest.class)))
                .thenThrow(new ConflictException("DEPARTMENT_CODE_CONFLICT",
                        "A department with this code already exists in the branch"));

        mockMvc.perform(post("/api/v1/departments")
                        .contentType("application/json")
                        .content("{\"name\":\"Cardiology\",\"code\":\"CARD\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("DEPARTMENT_CODE_CONFLICT"));
    }

    @Test
    void deleteDepartmentReturnsInactiveResource() throws Exception {
        UUID id = UUID.randomUUID();
        when(departmentService.delete(id))
                .thenReturn(new DepartmentResponse(id, UUID.randomUUID(), UUID.randomUUID(),
                        "Cardiology", "CARD", null, "INACTIVE", null, null));

        mockMvc.perform(delete("/api/v1/departments/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
    }

    @Test
    void missingServiceMasterReturnsNotFoundWithDomainCode() throws Exception {
        UUID id = UUID.randomUUID();
        when(serviceMasterService.get(id))
                .thenThrow(new ResourceNotFoundException("SERVICE_MASTER_NOT_FOUND", "Service master not found"));

        mockMvc.perform(get("/api/v1/service-masters/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("SERVICE_MASTER_NOT_FOUND"));
    }

    @Test
    void createServiceMasterWithBlankNameReturnsValidationError() throws Exception {
        mockMvc.perform(post("/api/v1/service-masters")
                        .contentType("application/json")
                        .content("{\"code\":\"CONSULT\",\"name\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[0]").value("name: must not be blank"));
    }
}
