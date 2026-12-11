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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hms.common.exception.GlobalExceptionHandler;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.master.controller.DepartmentController;
import com.hms.modules.master.dto.request.DepartmentStatusRequest;
import com.hms.modules.master.dto.response.DepartmentResponse;
import com.hms.modules.master.service.DepartmentService;
@ExtendWith(MockitoExtension.class)
class DepartmentControllerWebTest {

    @Mock
    private DepartmentService service;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new DepartmentController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listReturnsStandardEnvelopeAndEchoesRequestId() throws Exception {
        String requestId = UUID.randomUUID().toString();
        when(service.list(any(), any(), anyInt(), anyInt()))
                .thenReturn(PageResponse.of(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/departments")
                        .requestAttr(RequestIdFilter.REQUEST_ATTRIBUTE, requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.requestId").value(requestId));
    }

    @Test
    void bookingOptionsReturnsBackendDepartmentList() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.bookingOptions()).thenReturn(List.of(
                new DepartmentResponse(id, null, null, "Cardiology", "CARD", null, "ACTIVE", null, null, 4, 2)));

        mockMvc.perform(get("/api/v1/departments/booking-options"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(id.toString()))
                .andExpect(jsonPath("$.data[0].name").value("Cardiology"))
                .andExpect(jsonPath("$.data[0].activeDoctorCount").value(4))
                .andExpect(jsonPath("$.data[0].inactiveDoctorCount").value(2));
    }

    @Test
    void changeStatusReturnsUpdatedEnvelope() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.changeStatus(eq(id), any(DepartmentStatusRequest.class)))
                .thenReturn(new DepartmentResponse(id, null, null, "Cardiology", "CARD", null,
                        "INACTIVE", null, null));

        mockMvc.perform(patch("/api/v1/departments/{id}/status", id)
                        .contentType("application/json")
                        .content("{\"status\":\"inactive\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(id.toString()))
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
    }

    @Test
    void changeStatusWithBlankStatusReturnsValidationError() throws Exception {
        mockMvc.perform(patch("/api/v1/departments/{id}/status", UUID.randomUUID())
                        .contentType("application/json")
                        .content("{\"status\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }
}
