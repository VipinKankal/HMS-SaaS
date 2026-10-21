package com.hms.modules.ipd;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.ipd.dto.request.RoomRequest;
import com.hms.modules.ipd.dto.response.RoomResponse;
import com.hms.modules.ipd.entity.Room;
import com.hms.modules.ipd.entity.Ward;
import com.hms.modules.ipd.repository.RoomRepository;
import com.hms.modules.ipd.repository.WardRepository;
import com.hms.modules.ipd.service.RoomService;
@ExtendWith(MockitoExtension.class)
class RoomServiceTest {

    @Mock
    private RoomRepository repository;

    @Mock
    private WardRepository wardRepository;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private RoomService service;

    @Test
    void createPersistsRoomUnderWard() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID wardId = UUID.randomUUID();
        Ward ward = new Ward();
        ward.setId(wardId);
        ward.setOrganizationId(organizationId);
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(wardRepository.findById(wardId)).thenReturn(Optional.of(ward));
        when(repository.existsByWardIdAndRoomNumberIgnoreCase(wardId, "101")).thenReturn(false);
        when(repository.save(any(Room.class))).thenAnswer(invocation -> {
            Room entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        RoomResponse response = service.create(new RoomRequest(wardId, "101", "GENERAL", null));

        assertThat(response.id()).isNotNull();
        assertThat(response.wardId()).isEqualTo(wardId);
        assertThat(response.roomNumber()).isEqualTo("101");
        assertThat(response.status()).isEqualTo("ACTIVE");
        verify(authorizationService).requireOrganizationMatch(organizationId);
        verify(auditService).record(any());
    }

    @Test
    void createThrowsWhenWardMissing() {
        UUID wardId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(UUID.randomUUID());
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());
        when(wardRepository.findById(wardId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new RoomRequest(wardId, "101", "GENERAL", null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("WARD_NOT_FOUND"));
    }

    @Test
    void getThrowsWhenMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("ROOM_NOT_FOUND"));
    }

    @Test
    void listFiltersByWard() {
        UUID wardId = UUID.randomUUID();
        when(repository.findByWardId(eq(wardId), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        service.list(wardId, null, 0, 20);

        verify(repository).findByWardId(eq(wardId), any(Pageable.class));
    }
}
