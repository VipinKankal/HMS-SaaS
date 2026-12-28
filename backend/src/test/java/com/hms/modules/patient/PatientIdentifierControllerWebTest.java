package com.hms.modules.patient;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.GlobalExceptionHandler;
import com.hms.modules.patient.controller.PatientIdentifierController;
import com.hms.modules.patient.service.PatientIdentifierService;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PatientIdentifierControllerWebTest {

    @Mock
    private PatientIdentifierService service;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new PatientIdentifierController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void missingIdentifierViewPermissionReturnsForbidden() throws Exception {
        UUID patientId = UUID.randomUUID();
        when(service.list(patientId, 0, 20, false))
                .thenThrow(new AuthorizationException("ACCESS_DENIED", "Missing PATIENT_IDENTIFIER_VIEW"));

        mockMvc.perform(get("/api/v1/patients/{patientId}/identifiers", patientId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("ACCESS_DENIED"));
    }
}
