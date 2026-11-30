package com.hms.modules.ipd;
import com.hms.common.exception.*;
import com.hms.modules.audit.service.AuditService;
import com.hms.common.code.ServiceCodeService;
import com.hms.modules.ipd.dto.request.RoomRequest;
import com.hms.modules.ipd.dto.request.BulkRoomRequest;
import com.hms.modules.ipd.entity.*;
import com.hms.modules.ipd.repository.*;
import com.hms.modules.pricing.repository.ServicePriceVersionRepository;
import com.hms.modules.ipd.service.RoomService;
import com.hms.modules.ipd.service.FacilitySetupService;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoomServiceTest {
    @Mock RoomRepository repository;
    @Mock WardRepository wards;
    @Mock BedRepository beds;
    @Mock AuthorizationService auth;
    @Mock AuditService audit;
    @Mock ServiceCodeService serviceCodes;
    @Mock BedAssignmentRepository assignments;
    @Mock ServicePriceVersionRepository prices;
    @Mock FacilitySetupService facilitySetup;
    @InjectMocks RoomService service;
    UUID org = UUID.randomUUID(), branch = UUID.randomUUID(), wardId = UUID.randomUUID();
    RoomRequest request(String number, int capacity, String status) {
        return new RoomRequest(wardId, number, "GENERAL", status, "East", "Ground Floor", capacity, "ANY", "OXYGEN", "Notes");
    }
    void activeWard() {
        Ward ward = new Ward(); ward.setId(wardId); ward.setOrganizationId(org); ward.setBranchId(branch); ward.setStatus("ACTIVE");
        when(wards.findForUpdate(wardId)).thenReturn(Optional.of(ward));
        when(auth.requireBranchId()).thenReturn(branch);
    }
    Room existing() {
        Room room=new Room(); room.setId(UUID.randomUUID()); room.setWardId(wardId); room.setOrganizationId(org); room.setBranchId(branch); room.setStatus("ACTIVE"); room.setCapacity(4);
        when(repository.findForUpdate(room.getId())).thenReturn(Optional.of(room));
        when(auth.requireBranchId()).thenReturn(branch);
        return room;
    }
    @Test void createPersistsTrimmedNumberWithoutCreatingBedsOrPrices() {
        activeWard(); when(auth.requireOrganizationId()).thenReturn(org);
        when(serviceCodes.next("ROM")).thenReturn("ROM001");
        when(repository.save(any())).thenAnswer(i -> { Room r=i.getArgument(0); r.setId(UUID.randomUUID()); return r; });
        var response=service.create(request(" 101 ", 2, null));
        assertThat(response.roomNumber()).isEqualTo("101"); assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.capacity()).isEqualTo(2); assertThat(response.branchId()).isEqualTo(branch);
        assertThat(response.serviceCode()).isEqualTo("ROM001");
        verify(auth).requireRole("HOSPITAL_ADMIN"); verify(beds, never()).save(any()); verify(audit).record(any());
    }
    @Test void bulkCreateGeneratesSequentialRoomsInOneCallWithoutBeds() {
        activeWard(); when(auth.requireOrganizationId()).thenReturn(org);
        when(repository.save(any())).thenAnswer(i -> { Room r=i.getArgument(0); r.setId(UUID.randomUUID()); return r; });
        var result=service.createBulk(new BulkRoomRequest(wardId,"R-",101,3,"GENERAL",4,"ANY","ACTIVE",null,null,null));
        assertThat(result).extracting((com.hms.modules.ipd.dto.response.RoomResponse response) -> response.roomNumber()).containsExactly("R-101","R-102","R-103");
        verify(repository,times(3)).save(any()); verify(beds,never()).save(any());
        verify(audit).record(argThat(entry -> entry.action().equals("ROOMS_BULK_CREATED")));
    }
    @Test void bulkCreateRejectsExistingNumberBeforePersistingAnyRoom() {
        activeWard(); when(auth.requireOrganizationId()).thenReturn(org);
        when(repository.existsByWardIdAndRoomNumberIgnoreCase(eq(wardId), anyString())).thenReturn(false);
        when(repository.existsByWardIdAndRoomNumberIgnoreCase(wardId,"R-102")).thenReturn(true);
        assertThatThrownBy(() -> service.createBulk(new BulkRoomRequest(wardId,"R-",101,3,"GENERAL",4,"ANY","ACTIVE",null,null,null)))
                .isInstanceOf(ConflictException.class).hasMessageContaining("R-102");
        verify(repository,never()).save(any());
    }
    @Test void unauthorizedRoleRejectedBeforePersistence() {
        doThrow(new AuthorizationException("ACCESS_DENIED", "Denied")).when(auth).requireRole("HOSPITAL_ADMIN");
        assertThatThrownBy(() -> service.create(request("101",1,"ACTIVE"))).isInstanceOf(AuthorizationException.class);
        verifyNoInteractions(repository, wards, beds);
    }
    @Test void rejectsCrossBranchWard() {
        activeWard(); when(auth.requireOrganizationId()).thenReturn(org); when(auth.requireBranchId()).thenReturn(UUID.randomUUID());
        assertThatThrownBy(() -> service.create(request("101",1,"ACTIVE"))).isInstanceOf(AuthorizationException.class);
        verify(repository, never()).save(any());
    }
    @Test void rejectsCrossOrganizationWard() {
        activeWard(); when(auth.requireOrganizationId()).thenReturn(org);
        doThrow(new AuthorizationException("ORGANIZATION_ACCESS_DENIED", "Denied")).when(auth).requireOrganizationMatch(org);
        assertThatThrownBy(() -> service.create(request("101",1,"ACTIVE"))).isInstanceOf(AuthorizationException.class);
    }
    @Test void rejectsInactiveWard() {
        activeWard(); when(auth.requireOrganizationId()).thenReturn(org);
        wards.findForUpdate(wardId).orElseThrow().setStatus("INACTIVE");
        assertThatThrownBy(() -> service.create(request("101",1,"ACTIVE"))).isInstanceOf(ConflictException.class).hasMessage("Select an active ward");
    }
    @Test void rejectsDuplicateWithinWardUnderParentLock() {
        activeWard(); when(auth.requireOrganizationId()).thenReturn(org);
        when(repository.existsByWardIdAndRoomNumberIgnoreCase(wardId,"101")).thenReturn(true);
        assertThatThrownBy(() -> service.create(request("101",1,"ACTIVE"))).isInstanceOf(ConflictException.class);
        var order=inOrder(wards,repository); order.verify(wards).findForUpdate(wardId); order.verify(repository).existsByWardIdAndRoomNumberIgnoreCase(wardId,"101");
        verify(repository,never()).save(any());
    }
    @Test void rejectsInvalidCapacity() { assertThatThrownBy(() -> service.create(request("101",0,"ACTIVE"))).isInstanceOf(ConflictException.class); verifyNoInteractions(repository); }
    @Test void rejectsUnknownFacility() {
        var r=new RoomRequest(wardId,"101","GENERAL","ACTIVE",null,"Ground",1,"ANY","UNKNOWN",null);
        assertThatThrownBy(() -> service.create(r)).isInstanceOf(ConflictException.class);
    }
    @Test void rejectsCapacityBelowConfiguredBeds() {
        Room room=existing(); activeWard(); when(beds.countByRoomIdAndDeletedAtIsNull(room.getId())).thenReturn(3L);
        assertThatThrownBy(() -> service.update(room.getId(),request("101",2,"ACTIVE"))).isInstanceOf(ConflictException.class).hasMessageContaining("configured bed count");
    }
    @Test void allowsDeactivationWithAvailableBedsAndPreservesConfiguration() {
        Room room=existing();
        when(repository.save(room)).thenReturn(room);
        assertThat(service.changeStatus(room.getId(),"INACTIVE","Room closure").status()).isEqualTo("INACTIVE");
        verify(beds, never()).delete(any());
    }
    @Test void rejectsStaleRoomEditsUnderLock() {
        Room room=existing(); room.setUpdatedAt(java.time.Instant.now());
        RoomRequest stale=new RoomRequest(wardId,"101","GENERAL","ACTIVE",null,"Ground",1,"ANY",null,null,java.time.Instant.EPOCH);
        assertThatThrownBy(() -> service.update(room.getId(),stale)).isInstanceOf(ConflictException.class).hasMessageContaining("changed since");
        verify(repository,never()).save(any());
    }
    @Test void rejectsWardMoveWhenRoomHasBeds() {
        Room room=existing(); room.setWardId(UUID.randomUUID());
        when(beds.countByRoomIdAndDeletedAtIsNull(room.getId())).thenReturn(1L);
        assertThatThrownBy(() -> service.update(room.getId(),request("101",2,"ACTIVE"))).isInstanceOf(ConflictException.class);
    }
    @Test void listAlwaysUsesAuthenticatedTenantAndBranch() {
        when(auth.requireOrganizationId()).thenReturn(org); when(auth.requireBranchId()).thenReturn(branch);
        when(repository.searchByOrgAndBranch(eq(org),eq(branch),eq(wardId),eq("ACTIVE"),isNull(),isNull(),isNull(),any())).thenReturn(Page.empty());
        service.list(wardId,null,0,20); verify(repository).searchByOrgAndBranch(eq(org),eq(branch),eq(wardId),eq("ACTIVE"),isNull(),isNull(),isNull(),any());
    }
    @Test void viewRejectsAnotherBranch() {
        Room room=new Room(); room.setOrganizationId(org); room.setBranchId(UUID.randomUUID());
        UUID id=UUID.randomUUID(); when(repository.findById(id)).thenReturn(Optional.of(room)); when(auth.requireBranchId()).thenReturn(branch);
        assertThatThrownBy(() -> service.get(id)).isInstanceOf(AuthorizationException.class);
    }
    @Test void missingRoomIsNotFound() { UUID id=UUID.randomUUID(); assertThatThrownBy(() -> service.get(id)).isInstanceOf(ResourceNotFoundException.class); }
    @Test void deleteArchivesRoomWithAvailableBedsWithoutDeletingHistory() {
        Room room=existing();
        when(repository.save(room)).thenReturn(room);
        assertThat(service.delete(room.getId(), "Room is being removed").status()).isEqualTo("ARCHIVED");
        assertThat(room.getDeletedAt()).isNotNull();
    }
    @Test void hardDeleteRequiresArchivedRoomAndNoBeds() {
        Room room=existing(); room.setStatus("ARCHIVED"); room.setDeletedAt(java.time.Instant.now());
        when(beds.countByRoomId(room.getId())).thenReturn(1L);
        assertThatThrownBy(() -> service.hardDelete(room.getId()))
                .isInstanceOf(ConflictException.class).hasMessageContaining("Remove all beds");
        verify(repository,never()).delete(any(Room.class));
    }
    @Test void hardDeleteRejectsRoomThatIsNotArchived() {
        Room room=existing();
        assertThatThrownBy(() -> service.hardDelete(room.getId()))
                .isInstanceOf(ConflictException.class).hasMessageContaining("Only archived rooms");
        verify(repository,never()).delete(any(Room.class));
    }
    @Test void hardDeleteRemovesUnreferencedArchivedRoom() {
        Room room=existing(); room.setStatus("ARCHIVED"); room.setDeletedAt(java.time.Instant.now());
        service.hardDelete(room.getId());
        verify(repository).delete(room); verify(repository).flush(); verify(audit).record(any());
    }
}
