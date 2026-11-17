package com.hms.modules.ipd.service;

import com.hms.common.exception.*;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.modules.audit.service.AuditService;
import com.hms.common.code.ServiceCodeService;
import com.hms.modules.ipd.dto.request.BedRequest;
import com.hms.modules.ipd.dto.request.BulkBedRequest;
import com.hms.modules.ipd.dto.response.BedResponse;
import com.hms.modules.ipd.entity.*;
import com.hms.modules.ipd.mapper.BedMapper;
import com.hms.modules.ipd.repository.*;
import com.hms.security.AuthorizationService;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;

@Service
public class BedService {
    private final BedRepository repository;
    private final RoomRepository rooms;
    private final WardRepository wards;
    private final BedAssignmentRepository assignments;
    private final AuthorizationService auth;
    private final AuditService audit;
    private final BedInventoryOptions options;
    private final ServiceCodeService serviceCodes;
    public BedService(BedRepository repository, RoomRepository rooms, BedAssignmentRepository assignments,
                      AuthorizationService auth, AuditService audit, WardRepository wards, BedInventoryOptions options,
                      ServiceCodeService serviceCodes) {
        this.repository=repository; this.rooms=rooms; this.assignments=assignments; this.auth=auth;
        this.audit=audit; this.wards=wards; this.options=options; this.serviceCodes=serviceCodes;
    }
    private void readAccess() {
        auth.requireRole("HOSPITAL_ADMIN");
    }
    @Transactional(readOnly=true)
    public BedInventoryOptions.Options options() { auth.requireRole("HOSPITAL_ADMIN"); return options.response(); }
    @Transactional(readOnly=true)
    public PageResponse<BedResponse> list(UUID roomId, UUID wardId, String status, int page, int size) {
        return list(roomId,wardId,status,null,null,null,page,size);
    }
    @Transactional(readOnly=true)
    public PageResponse<BedResponse> list(UUID roomId, UUID wardId, String status, String type, Boolean active,
                                         String search, int page, int size) {
        readAccess();
        return PageResponse.from(repository.searchInventory(auth.requireOrganizationId(),auth.requireBranchId(),
                wardId,roomId,blank(status),blank(type),active,blank(search),
                PageRequests.of(page,size,Sort.by("bedNumber"))), this::response);
    }
    @Transactional(readOnly=true)
    public PageResponse<BedResponse> listAvailable(UUID roomId, UUID wardId, int page, int size) {
        return list(roomId,wardId,"AVAILABLE",null,true,null,page,size);
    }
    @Transactional(readOnly=true)
    public BedResponse get(UUID id) { readAccess(); return response(require(id,false)); }
    @Transactional
    public BedResponse create(BedRequest request) {
        auth.requireRole("HOSPITAL_ADMIN"); validate(request);
        String status=request.status()==null ? "AVAILABLE" : request.status();
        if (!Set.of("AVAILABLE","MAINTENANCE").contains(status)) invalid("BED_INITIAL_STATUS_INVALID","Initial status must be AVAILABLE or MAINTENANCE");
        Bed bed=new Bed(); bed.setOrganizationId(auth.requireOrganizationId()); bed.setBranchId(auth.requireBranchId());
        place(bed,request,null);
        unique(request.bedNumber(),null);
        BedMapper.apply(bed,request); bed.setWardId(placementWard(request));
        bed.setServiceCode(serviceCodes.next("BED"));
        bed.setStatus(status); bed.setCreatedAt(Instant.now());
        return save(bed,"BED_CREATE");
    }
    @Transactional
    public List<BedResponse> createBulk(BulkBedRequest request) {
        auth.requireRole("HOSPITAL_ADMIN");
        if (!options.validType(request.bedType())) invalid("BED_TYPE_INVALID","Select a configured bed type");
        if (!options.validEquipment(request.equipment())) invalid("BED_EQUIPMENT_INVALID","Unknown equipment code");
        String status=request.status()==null ? "AVAILABLE" : request.status();
        if (!Set.of("AVAILABLE","MAINTENANCE").contains(status)) invalid("BED_INITIAL_STATUS_INVALID","Initial status must be AVAILABLE or MAINTENANCE");
        Room room=rooms.findForUpdate(request.roomId()).orElseThrow(() -> new ResourceNotFoundException("ROOM_NOT_FOUND","Room not found"));
        scope(room.getOrganizationId(),room.getBranchId());
        if (!"ACTIVE".equals(room.getStatus())) conflict("ROOM_INACTIVE","Select an active room");
        if (!request.wardId().equals(room.getWardId())) invalid("BED_WARD_MISMATCH","Room must belong to the selected Ward");
        Ward ward=wards.findForUpdate(room.getWardId()).orElseThrow(() -> new ResourceNotFoundException("WARD_NOT_FOUND","Ward not found"));
        scope(ward.getOrganizationId(),ward.getBranchId());
        if (!"ACTIVE".equals(ward.getStatus())) conflict("WARD_INACTIVE","Select an active Ward");
        if (room.getCapacity()==null) conflict("ROOM_CAPACITY_REQUIRED","Configure room capacity before adding beds");
        if (repository.countByRoomId(room.getId())+request.count()>room.getCapacity()) conflict("ROOM_CAPACITY_EXCEEDED","Requested beds exceed the room's remaining capacity");
        List<Bed> created=new ArrayList<>(); Set<String> generated=new HashSet<>();
        for (int i=0;i<request.count();i++) {
            long number=(long)request.startingNumber()+i;
            String suffix=request.startingNumber()<10 && request.startingNumber()+request.count()-1<10 ? "0"+number : Long.toString(number);
            String code=request.prefix()+suffix;
            if (code.length()>50 || !code.matches("[A-Za-z0-9][A-Za-z0-9 _/-]{0,49}")) invalid("BED_NUMBER_INVALID","Generated Bed Number is invalid");
            if (!generated.add(code.toLowerCase(Locale.ROOT))) conflict("BED_NUMBER_ALREADY_EXISTS","Generated Bed Numbers contain duplicates");
            unique(code,null);
            Bed bed=new Bed(); bed.setOrganizationId(auth.requireOrganizationId()); bed.setBranchId(auth.requireBranchId());
            bed.setWardId(ward.getId()); bed.setRoomId(room.getId()); bed.setBedNumber(code); bed.setBedType(request.bedType());
            bed.setServiceCode(serviceCodes.next("BED"));
            bed.setStatus(status); bed.setEligibility(eligibility(room.getEligibility())); bed.setActive(true);
            bed.setEquipment(request.equipment()==null ? "" : String.join(",",request.equipment())); bed.setNotes(request.notes()); bed.setCreatedAt(Instant.now()); bed.setUpdatedAt(Instant.now());
            created.add(bed);
        }
        try { List<Bed> saved=repository.saveAllAndFlush(created); audit.record(AuditService.AuditEntry.of("IPD","BEDS_BULK_CREATED","Room",room.getId())); return saved.stream().map(this::response).toList(); }
        catch (org.springframework.dao.DataIntegrityViolationException exception) { throw new ConflictException("BED_NUMBER_ALREADY_EXISTS","A generated Bed Number already exists in this branch"); }
    }
    @Transactional
    public BedResponse update(UUID id, BedRequest request) {
        auth.requireRole("HOSPITAL_ADMIN"); validate(request);
        Bed bed=require(id,true);
        if (request.expectedUpdatedAt()!=null && !request.expectedUpdatedAt().equals(bed.getUpdatedAt()))
            conflict("CONCURRENT_MODIFICATION","Bed changed since it was loaded; refresh before saving");
        UUID targetWard=placementWard(request);
        boolean moved=!Objects.equals(bed.getRoomId(),request.roomId()) || !Objects.equals(bed.getWardId(),targetWard);
        boolean assigned=assignments.existsByBedIdAndStatus(id,"ACTIVE");
        boolean protectedState=assigned || Set.of("OCCUPIED","RESERVED").contains(Objects.toString(bed.getStatus(),""));
        if (protectedState && (Boolean.FALSE.equals(request.active()) || moved || !Objects.equals(eligibility(bed.getEligibility()),eligibility(request.eligibility())) || !Objects.equals(bed.getBedType(),request.bedType())))
            conflict("BED_IN_USE","Occupied or reserved beds cannot be deactivated, relocated or reclassified");
        if ((moved || !bed.getBedNumber().equals(request.bedNumber()) || !Objects.equals(bed.getBedType(),request.bedType())) && assignments.existsByBedId(id))
            conflict("BED_HISTORY_IMMUTABLE","Placement, number and type of a historically assigned bed cannot be changed");
        String status=request.status()==null ? bed.getStatus() : request.status();
        if (!Objects.equals(status,bed.getStatus())) {
            if (protectedState || !Set.of("AVAILABLE","MAINTENANCE").contains(Objects.toString(bed.getStatus(),"")) || !Set.of("AVAILABLE","MAINTENANCE").contains(status))
                conflict("BED_STATUS_WORKFLOW_REQUIRED","Occupancy and cleaning states require their authorized lifecycle workflow");
        }
        place(bed,request,bed.getRoomId()); unique(request.bedNumber(),id);
        BedMapper.apply(bed,request); bed.setWardId(targetWard); bed.setStatus(status);
        return save(bed,"BED_UPDATE");
    }
    @Transactional
    public BedResponse delete(UUID id) {
        auth.requireRole("HOSPITAL_ADMIN");
        Bed bed = require(id, true);
        if (assignments.existsByBedIdAndStatus(id, "ACTIVE")
                || Set.of("OCCUPIED", "RESERVED").contains(Objects.toString(bed.getStatus(), "")))
            conflict("BED_IN_USE", "A bed with an active admission cannot be deleted");
        bed.setActive(false);
        bed.setDeletedAt(Instant.now());
        return save(bed, "BED_DELETE");
    }
    @Transactional
    public BedResponse completeCleaning(UUID id) {
        auth.requireRole("HOSPITAL_ADMIN"); Bed bed=require(id,true);
        if (!bed.getActive() || !"CLEANING".equals(bed.getStatus()) || assignments.existsByBedIdAndStatus(id,"ACTIVE"))
            conflict("BED_CLEANING_TRANSITION_INVALID","Only an active unassigned Cleaning bed can be marked ready");
        // Check that placement is still active without treating the existing bed as new capacity.
        BedRequest current=new BedRequest(bed.getRoomId(),bed.getWardId(),bed.getBedNumber(),bed.getBedType(),null,
                bed.getEligibility(),Set.of(),bed.getNotes(),true,null);
        place(bed,current,bed.getRoomId()); bed.setStatus("AVAILABLE");
        return save(bed,"BED_CLEANING_COMPLETE");
    }
    private void place(Bed bed, BedRequest request, UUID oldRoom) {
        Room room=null;
        if (request.roomId()!=null) {
            room=rooms.findForUpdate(request.roomId()).orElseThrow(() -> new ResourceNotFoundException("ROOM_NOT_FOUND","Room not found"));
            scope(room.getOrganizationId(),room.getBranchId());
            if (!"ACTIVE".equals(room.getStatus())) conflict("ROOM_INACTIVE","Select an active room");
            if (request.wardId()!=null && !request.wardId().equals(room.getWardId())) invalid("BED_WARD_MISMATCH","Room must belong to the selected Ward");
            if (!request.roomId().equals(oldRoom)) {
                if (room.getCapacity()==null) conflict("ROOM_CAPACITY_REQUIRED","Configure room capacity before adding beds");
                if (repository.countByRoomId(room.getId())>=room.getCapacity()) conflict("ROOM_CAPACITY_EXCEEDED","Room capacity has been reached");
            }
            String parent=eligibility(room.getEligibility());
            if (!"ANY".equals(parent) && !parent.equals(eligibility(request.eligibility())))
                invalid("BED_ELIGIBILITY_INCOMPATIBLE","Bed eligibility must preserve the Room restriction");
        }
        UUID wardId=room==null ? request.wardId() : room.getWardId();
        if (wardId==null) invalid("WARD_REQUIRED","Ward is required");
        // Lock order matches Room writers: Room (if present), then Ward.
        Ward ward=wards.findForUpdate(wardId).orElseThrow(() -> new ResourceNotFoundException("WARD_NOT_FOUND","Ward not found"));
        scope(ward.getOrganizationId(),ward.getBranchId());
        if (!"ACTIVE".equals(ward.getStatus())) conflict("WARD_INACTIVE","Select an active Ward");
    }
    private UUID placementWard(BedRequest request) {
        if (request.wardId()!=null) return request.wardId();
        if (request.roomId()==null) { invalid("WARD_REQUIRED","Ward is required"); return null; }
        return rooms.findById(request.roomId()).orElseThrow(() -> new ResourceNotFoundException("ROOM_NOT_FOUND","Room not found")).getWardId();
    }
    private Bed require(UUID id, boolean lock) {
        Bed bed=(lock ? repository.findForUpdate(id) : repository.findById(id))
                .orElseThrow(() -> new ResourceNotFoundException("BED_NOT_FOUND","Bed not found"));
        if (bed.getDeletedAt() != null) throw new ResourceNotFoundException("BED_NOT_FOUND","Bed not found");
        scope(bed.getOrganizationId(),bed.getBranchId()); return bed;
    }
    private void scope(UUID org, UUID branch) {
        auth.requireOrganizationMatch(org);
        if (!auth.requireBranchId().equals(branch)) throw new AuthorizationException("BRANCH_ACCESS_DENIED","Bed inventory belongs to another branch");
    }
    private void validate(BedRequest request) {
        if (request.bedNumber()==null || !request.bedNumber().matches("[A-Za-z0-9][A-Za-z0-9 _/-]{0,49}")) invalid("BED_NUMBER_INVALID","Use a valid bed number of at most 50 characters");
        if (!options.validType(request.bedType())) invalid("BED_TYPE_INVALID","Select a configured bed type");
        if (!options.validEligibility(eligibility(request.eligibility()))) invalid("BED_ELIGIBILITY_INVALID","Select a supported eligibility value");
        if (!options.validEquipment(request.equipment())) invalid("BED_EQUIPMENT_INVALID","Unknown equipment code");
        if (request.notes()!=null && request.notes().length()>2000) invalid("BED_NOTES_INVALID","Notes must be at most 2000 characters");
    }
    private void unique(String number, UUID excluded) {
        if (repository.numberExists(auth.requireBranchId(),number,excluded)) conflict("BED_NUMBER_ALREADY_EXISTS","This bed number already exists in the assigned branch");
    }
    private BedResponse save(Bed bed, String action) {
        bed.setUpdatedAt(Instant.now());
        try { repository.saveAndFlush(bed); }
        catch (org.springframework.dao.DataIntegrityViolationException exception) {
            throw new ConflictException("BED_NUMBER_ALREADY_EXISTS","This bed number already exists in the assigned branch");
        }
        audit.record(AuditService.AuditEntry.of("IPD",action,"Bed",bed.getId())); return response(bed);
    }
    private BedResponse response(Bed bed) {
        String ward=bed.getWardId()==null ? null : wards.findById(bed.getWardId()).map(entity -> entity.getName()).orElse(null);
        String room=bed.getRoomId()==null ? null : rooms.findById(bed.getRoomId()).map(entity -> entity.getRoomNumber()).orElse(null);
        return BedMapper.toResponse(bed).withPlacement(ward,room);
    }
    private static String eligibility(String value) { return value==null || value.isBlank() ? "ANY" : value; }
    private static String blank(String value) { return value==null || value.isBlank() ? null : value.trim(); }
    private static void invalid(String code,String message) { throw new BusinessValidationException(code,message); }
    private static void conflict(String code,String message) { throw new ConflictException(code,message); }
}
