package com.hms.modules.clinical;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.hms.modules.clinical.controller.ClinicalNoteController;
import com.hms.modules.clinical.dto.response.ClinicalNoteResponse;
import com.hms.modules.clinical.service.ClinicalNoteService;
import com.hms.common.exception.GlobalExceptionHandler;
class ClinicalNoteControllerWebTest {
    ClinicalNoteService service;
    MockMvc mvc;

    @BeforeEach void setup() {
        service = mock(ClinicalNoteService.class);
        mvc = MockMvcBuilders.standaloneSetup(new ClinicalNoteController(service))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test void visitCreationReturnsPersistedServiceResult() throws Exception {
        UUID visit = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        when(service.createByVisit(eq(visit), any())).thenReturn(new ClinicalNoteResponse(
                id, UUID.randomUUID(), visit, null, UUID.randomUUID(), "Progress", "Content",
                1, "DRAFT", null, now, now));
        mvc.perform(post("/api/v1/opd/visits/{id}/clinical-notes", visit)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"noteType\":\"Progress\",\"content\":\"Content\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("success").value(true))
                .andExpect(jsonPath("data.id").value(id.toString()))
                .andExpect(jsonPath("data.opdVisitId").value(visit.toString()));
        verify(service).createByVisit(eq(visit), any());
    }

    @Test void rejectsEmptyContentAndClientFinalization() throws Exception {
        for (String body : new String[]{"{\"content\":\" \"}",
                "{\"content\":\"Content\",\"status\":\"FINAL\"}"}) {
            mvc.perform(post("/api/v1/opd/visits/{id}/clinical-notes", UUID.randomUUID())
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("success").value(false));
        }
        verifyNoInteractions(service);
    }
}
