package com.hms.modules.ipd;

import com.hms.common.exception.*;
import com.hms.modules.audit.service.AuditService;
import com.hms.common.code.ServiceCodeService;
import com.hms.modules.ipd.dto.request.BedRequest;
import com.hms.modules.ipd.entity.*;
import com.hms.modules.ipd.repository.*;
import com.hms.modules.pricing.repository.ServicePriceVersionRepository;
import com.hms.modules.ipd.service.*;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BedServiceTest {
    @Mock BedRepository repository;
    @Mock RoomRepository rooms;
    @Mock WardRepository wards;
    @Mock BedAssignmentRepository assignments;
    @Mock AuthorizationService auth;
    @Mock AuditService audit;
    @Mock ServiceCodeService serviceCodes;
    @Mock ServicePriceVersionRepository prices;
    @Mock FacilitySetupService facilitySetup;
    @Spy BedInventoryOptions options=new BedInventoryOptions(List.of("STANDARD","ICU"),List.of("OXYGEN"),List.of("ANY","MALE","FEMALE","PEDIATRIC","MATERNITY"));
    @InjectMocks BedService service;
    UUID org=UUID.randomUUID(), branch=UUID.randomUUID(), ward=UUID.randomUUID(), roomId=UUID.randomUUID();
    BedRequest request(UUID room,String number,String status) { return new BedRequest(room,ward,number,"STANDARD",status); }
    void identity() { when(auth.requireBranchId()).thenReturn(branch); }
    void placement() {
        identity(); Ward w=new Ward(); w.setId(ward); w.setOrganizationId(org); w.setBranchId(branch); w.setStatus("ACTIVE");
        when(wards.findForUpdate(ward)).thenReturn(Optional.of(w));
    }
    Room room() {
        identity(); Room r=new Room(); r.setId(roomId); r.setOrganizationId(org); r.setBranchId(branch); r.setWardId(ward); r.setStatus("ACTIVE"); r.setCapacity(2);
        when(rooms.findForUpdate(roomId)).thenReturn(Optional.of(r)); return r;
    }
    Bed existing(String status) {
        identity(); Bed b=new Bed(); b.setId(UUID.randomUUID()); b.setOrganizationId(org); b.setBranchId(branch); b.setWardId(ward); b.setBedNumber("B1"); b.setBedType("STANDARD"); b.setStatus(status);
        when(repository.findForUpdate(b.getId())).thenReturn(Optional.of(b)); return b;
    }
    void saving() { doAnswer(i->{ Bed b=i.getArgument(0); if(b.getId()==null)b.setId(UUID.randomUUID()); return b; }).when(repository).saveAndFlush(any()); }
    @Test void createsDirectWardBedWithoutRoomAdmissionOrPrice() {
        placement(); saving(); when(auth.requireOrganizationId()).thenReturn(org);
        when(serviceCodes.next("BED")).thenReturn("BED001");
        var b=service.create(request(null," B1 ",null));
        assertThat(b.roomId()).isNull(); assertThat(b.wardId()).isEqualTo(ward); assertThat(b.bedNumber()).isEqualTo("B1");
        assertThat(b.status()).isEqualTo("AVAILABLE"); assertThat(b.active()).isTrue();
        assertThat(b.serviceCode()).isEqualTo("BED001");
        verify(auth).requireRole("HOSPITAL_ADMIN"); verify(audit).record(any()); verify(rooms,never()).findForUpdate(any());
    }
    @Test void createsRoomBedWithCapacityLock() { placement(); room(); saving(); when(auth.requireOrganizationId()).thenReturn(org); assertThat(service.create(request(roomId,"B1","MAINTENANCE")).roomId()).isEqualTo(roomId); verify(rooms).findForUpdate(roomId); }
    @Test void unauthorizedRoleRejected() { doThrow(new AuthorizationException("ACCESS_DENIED","Denied")).when(auth).requireRole("HOSPITAL_ADMIN"); assertThatThrownBy(()->service.create(request(null,"B1",null))).isInstanceOf(AuthorizationException.class); verifyNoInteractions(repository,rooms,wards); }
    @Test void crossBranchWardRejected() { placement(); when(auth.requireOrganizationId()).thenReturn(org); wards.findForUpdate(ward).orElseThrow().setBranchId(UUID.randomUUID()); assertThatThrownBy(()->service.create(request(null,"B1",null))).isInstanceOf(AuthorizationException.class); }
    @Test void inactiveWardRejected() { placement(); when(auth.requireOrganizationId()).thenReturn(org); wards.findForUpdate(ward).orElseThrow().setStatus("INACTIVE"); assertThatThrownBy(()->service.create(request(null,"B1",null))).isInstanceOf(ConflictException.class); }
    @Test void roomWardMismatchRejected() { room().setWardId(UUID.randomUUID()); when(auth.requireOrganizationId()).thenReturn(org); assertThatThrownBy(()->service.create(request(roomId,"B1",null))).isInstanceOf(BusinessValidationException.class); }
    @Test void branchWideDuplicateRejected() { placement(); when(auth.requireOrganizationId()).thenReturn(org); when(repository.numberExists(branch,"B1",null)).thenReturn(true); assertThatThrownBy(()->service.create(request(null,"B1",null))).isInstanceOf(ConflictException.class); verify(repository,never()).saveAndFlush(any()); }
    @Test void invalidTypeRejected() { assertThatThrownBy(()->service.create(new BedRequest(null,ward,"B1","UNKNOWN",null))).isInstanceOf(BusinessValidationException.class); }
    @Test void customTypeRequiresExplicitMarker() {
        placement(); saving(); when(auth.requireOrganizationId()).thenReturn(org);
        when(serviceCodes.next("BED")).thenReturn("BED001");
        BedRequest request = new BedRequest(null,ward,"B1","Cardiac Bed",null,"ANY",Set.of(),null,true,null,true);
        assertThat(service.create(request).bedType()).isEqualTo("Cardiac Bed");
        assertThatThrownBy(() -> service.create(new BedRequest(null,ward,"B2","Cardiac Bed",null)))
                .isInstanceOf(BusinessValidationException.class);
    }
    @Test void clinicalInitialStatesRejected() { for(String state:List.of("OCCUPIED","RESERVED","CLEANING")) assertThatThrownBy(()->service.create(request(null,"B1",state))).isInstanceOf(BusinessValidationException.class); }
    @Test void invalidEquipmentRejected() { assertThatThrownBy(()->service.create(new BedRequest(null,ward,"B1","STANDARD",null,"ANY",Set.of("UNKNOWN"),null,true,null))).isInstanceOf(BusinessValidationException.class); }
    @Test void invalidNumberRejected() { assertThatThrownBy(()->service.create(request(null,"<B1>",null))).isInstanceOf(BusinessValidationException.class); }
    @Test void fullRoomRejected() { room(); when(auth.requireOrganizationId()).thenReturn(org); when(repository.countByRoomIdAndDeletedAtIsNull(roomId)).thenReturn(2L); assertThatThrownBy(()->service.create(request(roomId,"B1",null))).isInstanceOf(ConflictException.class); }
    @Test void missingRoomCapacityRejected() { room().setCapacity(null); when(auth.requireOrganizationId()).thenReturn(org); assertThatThrownBy(()->service.create(request(roomId,"B1",null))).isInstanceOf(ConflictException.class); }
    @Test void parentEligibilityCannotBeWeakened() { room().setEligibility("FEMALE"); when(auth.requireOrganizationId()).thenReturn(org); assertThatThrownBy(()->service.create(request(roomId,"B1",null))).isInstanceOf(BusinessValidationException.class); }
    @Test void occupiedAndReservedCannotBeDeactivated() {
        for(String state:List.of("OCCUPIED","RESERVED")) { Bed b=existing(state); assertThatThrownBy(()->service.update(b.getId(),new BedRequest(null,ward,"B1","STANDARD",state,"ANY",Set.of(),null,false,null))).isInstanceOf(ConflictException.class); }
    }
    @Test void historicalPlacementAndIdentityCannotChange() { Bed b=existing("AVAILABLE"); when(assignments.existsByBedId(b.getId())).thenReturn(true); assertThatThrownBy(()->service.update(b.getId(),request(null,"B2","AVAILABLE"))).isInstanceOf(ConflictException.class); }
    @Test void lifecycleStateCannotBeOverwrittenByMetadata() { Bed b=existing("CLEANING"); assertThatThrownBy(()->service.update(b.getId(),request(null,"B1","AVAILABLE"))).isInstanceOf(ConflictException.class); }
    @Test void cleaningCompletionIsExplicitAndAudited() { Bed b=existing("CLEANING"); placement(); saving(); assertThat(service.completeCleaning(b.getId()).status()).isEqualTo("AVAILABLE"); verify(audit).record(any()); }
    @Test void inactiveCleaningBedCannotBeMadeAvailable() { Bed b=existing("CLEANING"); b.setActive(false); assertThatThrownBy(()->service.completeCleaning(b.getId())).isInstanceOf(ConflictException.class); }
    @Test void foreignBedViewRejected() { identity(); UUID id=UUID.randomUUID(); Bed b=new Bed(); b.setBranchId(UUID.randomUUID()); when(repository.findById(id)).thenReturn(Optional.of(b)); assertThatThrownBy(()->service.get(id)).isInstanceOf(AuthorizationException.class); }
    @Test void availableListUsesPriceReadyActiveBedsInTheAssignedBranch() {
        identity();
        when(auth.requireOrganizationId()).thenReturn(org);
        when(repository.findAvailablePriceReady(eq(org),eq(branch),isNull(),isNull(),any(),any()))
                .thenReturn(Page.empty());
        service.listAvailable(null,null,0,20);
        verify(repository).findAvailablePriceReady(eq(org),eq(branch),isNull(),isNull(),any(),any());
    }
    @Test void missingBedIsNotFound() { assertThatThrownBy(()->service.get(UUID.randomUUID())).isInstanceOf(ResourceNotFoundException.class); }
    @Test void activeAdmissionBlocksBedDeletion() {
        Bed bed=existing("AVAILABLE");
        when(assignments.existsByBedIdAndStatus(bed.getId(),"ACTIVE")).thenReturn(true);
        assertThatThrownBy(()->service.delete(bed.getId(), "Bed is no longer needed")).isInstanceOf(ConflictException.class);
        verify(repository,never()).saveAndFlush(any());
    }
    @Test void hardDeleteBlocksBedsWithHistoricalAssignments() {
        Bed bed=existing("AVAILABLE"); bed.setDeletedAt(java.time.Instant.now());
        when(assignments.countByBedId(bed.getId())).thenReturn(1L);
        assertThatThrownBy(() -> service.hardDelete(bed.getId()))
                .isInstanceOf(ConflictException.class).hasMessageContaining("Historical bed assignments");
        verify(repository,never()).delete(any(Bed.class));
    }
    @Test void hardDeleteRejectsBedThatIsNotArchived() {
        Bed bed=existing("AVAILABLE");
        assertThatThrownBy(() -> service.hardDelete(bed.getId()))
                .isInstanceOf(ConflictException.class).hasMessageContaining("Only archived beds");
        verify(repository,never()).delete(any(Bed.class));
    }
    @Test void hardDeleteRemovesUnreferencedArchivedBed() {
        Bed bed=existing("AVAILABLE"); bed.setDeletedAt(java.time.Instant.now());
        service.hardDelete(bed.getId());
        verify(repository).delete(bed); verify(repository).flush(); verify(audit).record(any());
    }
}
