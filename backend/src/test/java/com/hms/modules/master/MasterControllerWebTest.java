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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hms.common.exception.GlobalExceptionHandler;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.master.controller.BloodGroupMasterController;
import com.hms.modules.master.controller.GenderMasterController;
import com.hms.modules.master.dto.request.GenderMasterRequest;
import com.hms.modules.master.dto.response.GenderMasterResponse;
import com.hms.modules.master.service.BloodGroupMasterService;
import com.hms.modules.master.service.GenderMasterService;
@ExtendWith(MockitoExtension.class)
class MasterControllerWebTest {

    @Mock
    private GenderMasterService genderMasterService;

    @Mock
    private BloodGroupMasterService bloodGroupMasterService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new GenderMasterController(genderMasterService),
                        new BloodGroupMasterController(bloodGroupMasterService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listReturnsStandardEnvelopeAndEchoesRequestId() throws Exception {
        String requestId = UUID.randomUUID().toString();
        when(genderMasterService.list(any(), anyInt(), anyInt()))
                .thenReturn(PageResponse.of(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/gender-masters")
                        .requestAttr(RequestIdFilter.REQUEST_ATTRIBUTE, requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.requestId").value(requestId));
    }

    @Test
    void missingGenderMasterReturnsNotFoundWithDomainCode() throws Exception {
        UUID id = UUID.randomUUID();
        when(genderMasterService.get(id))
                .thenThrow(new ResourceNotFoundException("GENDER_MASTER_NOT_FOUND", "Gender master not found"));

        mockMvc.perform(get("/api/v1/gender-masters/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("GENDER_MASTER_NOT_FOUND"));
    }

    @Test
    void malformedPathVariableReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/v1/gender-masters/not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"));
    }

    @Test
    void createReturnsCreatedEnvelope() throws Exception {
        UUID id = UUID.randomUUID();
        when(genderMasterService.create(any(GenderMasterRequest.class)))
                .thenReturn(new GenderMasterResponse(id, "F", "Female", "ACTIVE", null, null));

        mockMvc.perform(post("/api/v1/gender-masters")
                        .contentType("application/json")
                        .content("{\"code\":\"F\",\"name\":\"Female\",\"status\":\"ACTIVE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(id.toString()))
                .andExpect(jsonPath("$.data.code").value("F"));
    }

    @Test
    void createWithBlankNameReturnsValidationErrorWithoutEchoingValue() throws Exception {
        mockMvc.perform(post("/api/v1/gender-masters")
                        .contentType("application/json")
                        .content("{\"code\":\"F\",\"name\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[0]").value("name: must not be blank"));
    }

    @Test
    void createWithOversizedCodeReturnsValidationError() throws Exception {
        String oversizedCode = "X".repeat(31);

        mockMvc.perform(post("/api/v1/gender-masters")
                        .contentType("application/json")
                        .content("{\"code\":\"" + oversizedCode + "\",\"name\":\"Female\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void bloodGroupListReturnsStandardEnvelope() throws Exception {
        when(bloodGroupMasterService.list(any(), anyInt(), anyInt()))
                .thenReturn(PageResponse.of(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/blood-group-masters"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray());
    }
}
