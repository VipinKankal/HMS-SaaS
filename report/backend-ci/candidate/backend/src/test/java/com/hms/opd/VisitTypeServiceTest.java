package com.hms.modules.opd;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.response.PageResponse;
import com.hms.modules.opd.dto.request.VisitTypeRequest;
import com.hms.modules.opd.dto.response.VisitTypeResponse;
import com.hms.modules.opd.entity.VisitType;
import com.hms.modules.opd.repository.VisitTypeRepository;
import com.hms.modules.opd.service.VisitTypeService;
@ExtendWith(MockitoExtension.class)
class VisitTypeServiceTest {
    @Mock private com.hms.security.AuthorizationService authorization;

    @Mock
    private VisitTypeRepository repository;

    @InjectMocks
    private VisitTypeService service;

    @Test
    void list_returnsPagedResults() {
        VisitType visitType = new VisitType();
        visitType.setId(UUID.randomUUID());
        visitType.setName("OPD");
        visitType.setCode("OPD");
        visitType.setStatus("ACTIVE");
        visitType.setCreatedAt(Instant.now());
        visitType.setUpdatedAt(Instant.now());
        Page<VisitType> page = new PageImpl<>(List.of(visitType));
        when(repository.search(any(),any(),any(PageRequest.class))).thenReturn(page);

        PageResponse<VisitTypeResponse> response = service.list(null, 0, 20);
        assertEquals(1, response.content().size());
        assertEquals("OPD", response.content().get(0).name());
    }

    @Test
    void get_notFound_throws() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.get(id));
    }

    @Test
    void create_savesEntity() {
        VisitTypeRequest request = new VisitTypeRequest("OPD", "Outpatient", "desc", "ACTIVE");
        when(repository.save(any(VisitType.class))).thenAnswer(invocation -> invocation.getArgument(0));
        VisitTypeResponse response = service.create(request);
        assertEquals("OPD", response.code());
        assertEquals("Outpatient", response.name());
    }

    @Test
    void update_modifiesExisting() {
        UUID id = UUID.randomUUID();
        VisitType existing = new VisitType();
        existing.setId(id);
        UUID organizationId = UUID.randomUUID();
        existing.setOrganizationId(organizationId);
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        existing.setCode("OLD");
        existing.setName("Old");
        when(repository.findById(id)).thenReturn(Optional.of(existing));
        when(repository.save(any(VisitType.class))).thenAnswer(invocation -> invocation.getArgument(0));

        VisitTypeRequest request = new VisitTypeRequest("NEW", "New", "desc", "INACTIVE");
        VisitTypeResponse response = service.update(id, request);
        assertEquals("NEW", response.code());
        assertEquals("New", response.name());
    }
}
