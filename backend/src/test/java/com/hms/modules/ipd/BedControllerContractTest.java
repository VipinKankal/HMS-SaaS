package com.hms.modules.ipd;
import com.hms.common.exception.GlobalExceptionHandler;
import com.hms.modules.ipd.controller.BedController;
import com.hms.modules.ipd.service.BedService;
import org.junit.jupiter.api.*;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.http.MediaType;
import java.util.UUID;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
class BedControllerContractTest {
    BedService service;MockMvc mvc;
    String ward=UUID.randomUUID().toString();
    @BeforeEach void setup(){service=mock(BedService.class);mvc=MockMvcBuilders.standaloneSetup(new BedController(service)).setControllerAdvice(new GlobalExceptionHandler()).build();}
    @Test void directWardPayloadUsesExistingCreateMapping() throws Exception { mvc.perform(post("/api/v1/beds").contentType(MediaType.APPLICATION_JSON).content("{\"wardId\":\""+ward+"\",\"bedNumber\":\" B1 \",\"bedType\":\"STANDARD\",\"active\":true}" )).andExpect(status().isCreated());verify(service).create(argThat(r->r.roomId()==null && r.bedNumber().equals("B1"))); }
    @Test void bulkBedCreationEndpointIsNotAvailable() throws Exception { mvc.perform(post("/api/v1/beds/bulk").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isMethodNotAllowed());verifyNoInteractions(service); }
    @Test void missingPlacementRejected() throws Exception { mvc.perform(post("/api/v1/beds").contentType(MediaType.APPLICATION_JSON).content("{\"bedNumber\":\"B1\",\"bedType\":\"STANDARD\"}" )).andExpect(status().isBadRequest());verifyNoInteractions(service); }
    @Test void optionsAreReadOnlyBackendLookup() throws Exception {mvc.perform(get("/api/v1/beds/options")).andExpect(status().isOk());verify(service).options();}
    @Test void inventoryFiltersUseActualListMapping() throws Exception {mvc.perform(get("/api/v1/beds").param("wardId",ward).param("bedType","ICU").param("active","true").param("search","B1")).andExpect(status().isOk());verify(service).list(null,UUID.fromString(ward),null,"ICU",true,null,"B1",0,20);}
    @Test void cleaningActionUsesGuardedMapping() throws Exception {UUID id=UUID.randomUUID();mvc.perform(post("/api/v1/beds/"+id+"/cleaning-complete")).andExpect(status().isOk());verify(service).completeCleaning(id);}
}
