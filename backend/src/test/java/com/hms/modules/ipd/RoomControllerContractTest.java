package com.hms.modules.ipd;

import com.hms.common.exception.GlobalExceptionHandler;
import com.hms.modules.ipd.controller.RoomController;
import com.hms.modules.ipd.dto.request.RoomRequest;
import com.hms.modules.ipd.dto.request.BulkRoomRequest;
import com.hms.modules.ipd.entity.Room;
import com.hms.modules.ipd.mapper.RoomMapper;
import com.hms.modules.ipd.service.RoomService;
import org.junit.jupiter.api.*;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.util.UUID;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Controller contract/validation only; tenant/role decisions are exercised with real services separately. */
class RoomControllerContractTest {
    RoomService service;
    MockMvc mvc;
    String ward=UUID.randomUUID().toString();
    @BeforeEach void setup() {
        service=mock(RoomService.class);
        mvc=MockMvcBuilders.standaloneSetup(new RoomController(service)).setControllerAdvice(new GlobalExceptionHandler()).build();
    }
    String payload(String capacity, String category) {
        return "{\"wardId\":\""+ward+"\",\"roomNumber\":\" 101 \",\"roomType\":\""+category+"\",\"location\":\"Ground Floor\",\"capacity\":"+capacity+"}";
    }
    @Test void actualCreateMappingReturns201AfterPersistence() throws Exception {
        Room room=new Room(); room.setId(UUID.randomUUID()); room.setRoomNumber("101");
        when(service.create(any())).thenReturn(RoomMapper.toResponse(room));
        mvc.perform(post("/api/v1/rooms").contentType(MediaType.APPLICATION_JSON).content(payload("2","GENERAL")))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.data.roomNumber").value("101"));
        verify(service).create(argThat(request -> request.roomNumber().equals("101") && request.capacity()==2));
    }
    @Test void invalidCategoryIsRejectedBeforeService() throws Exception {
        mvc.perform(post("/api/v1/rooms").contentType(MediaType.APPLICATION_JSON).content(payload("2","INVALID"))).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
    @Test void invalidOrAbsentCapacityIsRejectedBeforeService() throws Exception {
        for(String capacity: new String[]{"0","-1","null","1.5","2147483648"})
            mvc.perform(post("/api/v1/rooms").contentType(MediaType.APPLICATION_JSON).content(payload(capacity,"GENERAL"))).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
    @Test void missingWardAndLocationAreRejectedBeforeService() throws Exception {
        mvc.perform(post("/api/v1/rooms").contentType(MediaType.APPLICATION_JSON).content("{\"roomNumber\":\"101\",\"roomType\":\"GENERAL\",\"capacity\":1}"))
            .andExpect(status().isBadRequest()); verifyNoInteractions(service);
    }
    @Test void updateUsesExistingPutMapping() throws Exception {
        UUID id=UUID.randomUUID(); when(service.update(eq(id),any(RoomRequest.class))).thenReturn(RoomMapper.toResponse(new Room()));
        mvc.perform(put("/api/v1/rooms/"+id).contentType(MediaType.APPLICATION_JSON).content(payload("2","GENERAL"))).andExpect(status().isOk());
        verify(service).update(eq(id),any(RoomRequest.class));
    }
    @Test void bulkCreateAcceptsBoundedSequentialRequest() throws Exception {
        when(service.createBulk(any(BulkRoomRequest.class))).thenReturn(java.util.List.of());
        mvc.perform(post("/api/v1/rooms/bulk").contentType(MediaType.APPLICATION_JSON)
                .content("{\"wardId\":\""+ward+"\",\"prefix\":\"R-\",\"startingNumber\":101,\"count\":3,\"roomType\":\"GENERAL\",\"capacity\":4,\"eligibility\":\"ANY\",\"status\":\"ACTIVE\"}"))
                .andExpect(status().isCreated());
        verify(service).createBulk(argThat(request -> request.count()==3 && request.startingNumber()==101));
    }
    @Test void bulkCreateRejectsMoreThanTwentyFiveRoomsBeforeService() throws Exception {
        mvc.perform(post("/api/v1/rooms/bulk").contentType(MediaType.APPLICATION_JSON)
                .content("{\"wardId\":\""+ward+"\",\"prefix\":\"R-\",\"startingNumber\":101,\"count\":26,\"roomType\":\"GENERAL\",\"capacity\":4}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
