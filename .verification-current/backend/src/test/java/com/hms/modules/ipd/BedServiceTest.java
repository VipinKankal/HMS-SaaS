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
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.ipd.dto.request.BedRequest;
import com.hms.modules.ipd.dto.response.BedResponse;
import com.hms.modules.ipd.entity.Bed;
import com.hms.modules.ipd.entity.Room;
import com.hms.modules.ipd.repository.BedAssignmentRepository;
import com.hms.modules.ipd.repository.BedRepository;
import com.hms.modules.ipd.repository.RoomRepository;
import com.hms.modules.ipd.service.BedService;
@ExtendWith(MockitoExtension.class)
class BedServiceTest {

    @Mock
    private BedRepository repository;

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private BedAssignmentRepository bedAssignmentRepository;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private BedService service;

    @Test
    void createDefaultsStatusToAvailableAndInheritsWard() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID wardId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        Room room = new Room();
        room.setId(roomId);
        room.setWardId(wardId);
        room.setOrganizationId(organizationId);
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(roomRepository.findById(roomId)).thenReturn(Optional.of(room));
        when(repository.existsByRoomIdAndBedNumberIgnoreCase(roomId, "B1")).thenReturn(false);
        when(repository.save(any(Bed.class))).thenAnswer(invocation -> {
            Bed entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        BedResponse response = service.create(new BedRequest(roomId, null, "B1", "STANDARD", null));

        assertThat(response.id()).isNotNull();
        assertThat(response.roomId()).isEqualTo(roomId);
        assertThat(response.wardId()).isEqualTo(wardId);
        assertThat(response.status()).isEqualTo("AVAILABLE");
        verify(auditService).record(any());
    }

    @Test
    void createThrowsWhenRoomMissing() {
        UUID roomId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(UUID.randomUUID());
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());
        when(roomRepository.findById(roomId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new BedRequest(roomId, null, "B1", "STANDARD", null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("ROOM_NOT_FOUND"));
    }

    @Test
    void updateRejectsStatusChangeWhileAssigned() {
        UUID id = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        Bed bed = new Bed();
        bed.setId(id);
        bed.setOrganizationId(UUID.randomUUID());
        bed.setStatus("OCCUPIED");
        Room room = new Room();
        room.setId(roomId);
        room.setOrganizationId(bed.getOrganizationId());
        when(repository.findById(id)).thenReturn(Optional.of(bed));
        when(roomRepository.findById(roomId)).thenReturn(Optional.of(room));
        when(repository.existsByRoomIdAndBedNumberIgnoreCaseAndIdNot(roomId, "B1", id)).thenReturn(false);
        when(bedAssignmentRepository.existsByBedIdAndStatus(id, "ACTIVE")).thenReturn(true);

        assertThatThrownBy(() -> service.update(id, new BedRequest(roomId, null, "B1", "STANDARD", "AVAILABLE")))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("BED_ALREADY_ASSIGNED"));
    }

    @Test
    void getThrowsWhenMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("BED_NOT_FOUND"));
    }

    @Test
    void listAvailableUsesAvailableStatus() {
        when(repository.findByStatus(eq("AVAILABLE"), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        service.listAvailable(null, null, 0, 20);

        verify(repository).findByStatus(eq("AVAILABLE"), any(Pageable.class));
    }
}
