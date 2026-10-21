package com.hms.modules.clinical;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.hms.modules.clinical.dto.request.DiagnosisMasterRequest;
import com.hms.modules.clinical.dto.response.DiagnosisMasterResponse;
import com.hms.modules.clinical.entity.DiagnosisMaster;
import com.hms.modules.clinical.repository.DiagnosisMasterRepository;
import com.hms.modules.clinical.service.DiagnosisMasterService;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.response.PageResponse;
@ExtendWith(MockitoExtension.class)
class DiagnosisMasterServiceTest {
    @Mock private com.hms.security.AuthorizationService authorization;

    @Mock
    private DiagnosisMasterRepository repository;

    @InjectMocks
    private DiagnosisMasterService service;

    @Test
    void list_returnsPagedResults() {
        DiagnosisMaster master = new DiagnosisMaster();
        master.setId(UUID.randomUUID());
        master.setCode("J00");
        master.setName("Common cold");
        master.setStatus("ACTIVE");
        master.setCreatedAt(Instant.now());
        master.setUpdatedAt(Instant.now());
        Page<DiagnosisMaster> page = new PageImpl<>(List.of(master));
        when(repository.findAll(any(Pageable.class))).thenReturn(page);

        PageResponse<DiagnosisMasterResponse> response = service.list(null, 0, 20);
        assertEquals(1, response.content().size());
        assertEquals("J00", response.content().get(0).code());
    }

    @Test
    void get_notFound_throws() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.get(id));
    }

    @Test
    void create_saves() {
        DiagnosisMasterRequest request = new DiagnosisMasterRequest("J01", "Sinusitis", "ACTIVE");
        when(repository.save(any(DiagnosisMaster.class))).thenAnswer(invocation -> invocation.getArgument(0));
        DiagnosisMasterResponse response = service.create(request);
        assertEquals("J01", response.code());
        assertEquals("Sinusitis", response.name());
    }
}