package com.hms.modules.patient;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.GlobalExceptionHandler;
import com.hms.modules.patient.controller.PatientController;
import com.hms.modules.patient.dto.request.PatientRequest;
import com.hms.modules.patient.dto.response.PatientResponse;
import com.hms.modules.patient.service.PatientService;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PatientControllerWebTest {

    @Mock
    private PatientService service;

    private MockMvc mockMvc;
    private jakarta.validation.ValidatorFactory validatorFactory;

    @BeforeEach
    void setUp() {
        validatorFactory = jakarta.validation.Validation.buildDefaultValidatorFactory();
        mockMvc = MockMvcBuilders.standaloneSetup(new PatientController(service))
                .setValidator(new org.springframework.validation.beanvalidation.SpringValidatorAdapter(
                        validatorFactory.getValidator()))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @AfterEach
    void tearDown() {
        validatorFactory.close();
    }

    @Test
    void acceptsUnknownEmergencyNamesAndReturnsPersistedRegistrationMode() throws Exception {
        UUID patientId = UUID.randomUUID();
        when(service.create(any(PatientRequest.class), eq("emergency-attempt-1")))
                .thenReturn(new PatientResponse(patientId, UUID.randomUUID(), "UHID000042",
                        "Unknown", null, "Emergency Patient", null, null, null, null, null,
                        "ACTIVE", null, Instant.now(), Instant.now(), "EMERGENCY", null));

        mockMvc.perform(post("/api/v1/patients")
                        .header("Idempotency-Key", "emergency-attempt-1")
                        .contentType("application/json")
                        .content("""
                                {"firstName":"","lastName":null,"registrationMode":"EMERGENCY"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.firstName").value("Unknown"))
                .andExpect(jsonPath("$.data.lastName").value("Emergency Patient"))
                .andExpect(jsonPath("$.data.registrationMode").value("EMERGENCY"));

        verify(service).create(any(PatientRequest.class), eq("emergency-attempt-1"));
    }

    @Test
    void patientCreatePermissionFailureReturnsForbidden() throws Exception {
        when(service.create(any(PatientRequest.class), eq("denied-attempt")))
                .thenThrow(new AuthorizationException("ACCESS_DENIED", "Missing required permission: PATIENT_CREATE"));

        mockMvc.perform(post("/api/v1/patients")
                        .header("Idempotency-Key", "denied-attempt")
                        .contentType("application/json")
                        .content("""
                                {"firstName":"Asha","lastName":"Verma","registrationMode":"STANDARD"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("ACCESS_DENIED"));
    }

    @Test
    void missingRegistrationModeIsRejectedAtTheApiBoundary() throws Exception {
        mockMvc.perform(post("/api/v1/patients")
                        .contentType("application/json")
                        .content("""
                                {"firstName":"Asha","dateOfBirth":"1990-04-12",
                                 "genderId":"%s","mobileNumber":"9876543210"}
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidPatientListRegistrationModeReturnsBadRequest() throws Exception {
        when(service.listDirectory(isNull(), isNull(), isNull(), isNull(), isNull(), eq("INVALID"),
                eq(0), eq(20), isNull()))
                .thenThrow(new BusinessValidationException("PATIENT_REGISTRATION_MODE_INVALID",
                        "Registration mode must be STANDARD or EMERGENCY"));

        mockMvc.perform(get("/api/v1/patients").param("registrationMode", "INVALID"))
                .andExpect(status().isBadRequest());
    }
}
