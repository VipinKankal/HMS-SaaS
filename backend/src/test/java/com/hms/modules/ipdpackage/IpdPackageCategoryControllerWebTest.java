package com.hms.modules.ipdpackage;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hms.common.exception.GlobalExceptionHandler;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.ipdpackage.controller.IpdPackageCategoryController;
import com.hms.modules.ipdpackage.dto.IpdPackageCategoryRequest;
import com.hms.modules.ipdpackage.dto.IpdPackageCategoryResponse;
import com.hms.modules.ipdpackage.dto.IpdPackageCategoryStatusRequest;
import com.hms.modules.ipdpackage.service.IpdPackageCategoryService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class IpdPackageCategoryControllerWebTest {
    @Mock
    private IpdPackageCategoryService service;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new IpdPackageCategoryController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listReturnsPaginatedEnvelopeAndRequestId() throws Exception {
        String requestId = UUID.randomUUID().toString();
        when(service.list(null, 0, 20)).thenReturn(PageResponse.of(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/hospital-admin/ipd-package-categories")
                        .requestAttr(RequestIdFilter.REQUEST_ATTRIBUTE, requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.requestId").value(requestId));
    }

    @Test
    void createReturnsGeneratedCodeAndCategory() throws Exception {
        UUID id = UUID.randomUUID();
        IpdPackageCategoryResponse response = new IpdPackageCategoryResponse(
                id, UUID.randomUUID(), UUID.randomUUID(), "IPC001", "Surgical",
                "Surgery packages", "ACTIVE", Instant.now(), Instant.now());
        when(service.create(any(IpdPackageCategoryRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/hospital-admin/ipd-package-categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Surgical","description":"Surgery packages","status":"ACTIVE"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(id.toString()))
                .andExpect(jsonPath("$.data.code").value("IPC001"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    void getReturnsCategoryById() throws Exception {
        UUID id = UUID.randomUUID();
        IpdPackageCategoryResponse response = new IpdPackageCategoryResponse(
                id, UUID.randomUUID(), UUID.randomUUID(), "IPC001", "Surgical",
                "Surgery packages", "ACTIVE", Instant.now(), Instant.now());
        when(service.get(id)).thenReturn(response);

        mockMvc.perform(get("/api/v1/hospital-admin/ipd-package-categories/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id.toString()))
                .andExpect(jsonPath("$.data.name").value("Surgical"));
    }

    @Test
    void blankNameIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/hospital-admin/ipd-package-categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" ","description":"Description","status":"ACTIVE"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateStatusAndDeleteRoutesDelegateToService() throws Exception {
        UUID id = UUID.randomUUID();
        IpdPackageCategoryResponse response = new IpdPackageCategoryResponse(
                id, UUID.randomUUID(), UUID.randomUUID(), "IPC001", "Surgical",
                "Updated", "ARCHIVED", Instant.now(), Instant.now());
        when(service.update(eq(id), any(IpdPackageCategoryRequest.class))).thenReturn(response);
        when(service.changeStatus(eq(id), any(IpdPackageCategoryStatusRequest.class))).thenReturn(response);
        when(service.delete(id, "Retired")).thenReturn(response);

        mockMvc.perform(put("/api/v1/hospital-admin/ipd-package-categories/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Surgical","description":"Updated","status":"INACTIVE"}
                                """))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/v1/hospital-admin/ipd-package-categories/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"INACTIVE","reason":"Temporary closure"}
                                """))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/v1/hospital-admin/ipd-package-categories/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"ARCHIVED","reason":"Retired"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ARCHIVED"));
    }
}
