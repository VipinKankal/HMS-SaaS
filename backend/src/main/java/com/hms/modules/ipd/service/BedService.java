package com.hms.modules.ipd.service;

import com.hms.common.exception.*;
import com.hms.common.catalog.MasterRecordStatus;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.modules.audit.service.AuditService;
import com.hms.common.code.ServiceCodeService;
import com.hms.modules.ipd.dto.request.BedRequest;
import com.hms.modules.ipd.dto.response.CatalogDependencyResponse;
import com.hms.modules.ipd.dto.response.DependencyCheckResponse;
import com.hms.modules.ipd.dto.response.BedResponse;
import com.hms.modules.ipd.entity.*;
import com.hms.modules.ipd.mapper.BedMapper;
import com.hms.modules.ipd.repository.*;
import com.hms.modules.pricing.repository.ServicePriceVersionRepository;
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
    private final ServicePriceVersionRepository prices;
    private final FacilitySetupService facilitySetup;
    public BedService(BedRepository repository, RoomRepository rooms, BedAssignmentRepository assignments,
                      AuthorizationService auth, AuditService audit, WardRepository wards, BedInventoryOptions options,
                      ServiceCodeService serviceCodes, ServicePriceVersionRepository prices,
                      FacilitySetupService facilitySetup) {
        this.repository=repository; this.rooms=rooms; this.assignments=assignments; this.auth=auth;
        this.audit=audit; this.wards=wards; this.options=options; this.serviceCodes=serviceCodes; this.prices=prices;
        this.facilitySetup=facilitySetup;
    }
    private void readAccess() {
        if (auth.hasRole("HOSPITAL_ADMIN")) return;
        auth.requireRole("RECEPTIONIST");
        auth.requirePermission("RECEP_BED_VIEW");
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
        return list(roomId, wardId, status, type, active, null, search, page, size);
    }
    @Transactional(readOnly=true)
    public PageResponse<BedResponse> list(UUID roomId, UUID wardId, String status, String type, Boolean active,
                                         String configurationStatus, String search, int page, int size) {
        readAccess();
        String filter = normalizeFilter(configurationStatus == null && active != null
                ? (active ? "ACTIVE" : "INACTIVE") : configurationStatus);
        UUID branchId=auth.requireBranchId();
        UUID visibleCreator=facilitySetup.visibleCreator(branchId,true);
        return PageResponse.from(repository.searchInventory(auth.requireOrganizationId(),auth.requireBranchId(),
                wardId,roomId,blank(status),blank(type),active,filter,blank(search),
                visibleCreator,
                PageRequests.of(page,size,Sort.by("bedNumber"))), this::response);
    }
    @Transactional(readOnly=true)
    public PageResponse<BedResponse> listAvailable(UUID roomId, UUID wardId, int page, int size) {
        readAccess();
        return PageResponse.from(repository.findAvailablePriceReady(
                auth.requireOrganizationId(), auth.requireBranchId(), roomId, wardId, Instant.now(),
                PageRequests.of(page, size)), this::response);
    }
    @Transactional(readOnly=true)
    public BedResponse get(UUID id) { readAccess(); return response(requireIncludingArchived(id,false)); }
    @Transactional(readOnly=true)
    public CatalogDependencyResponse dependencies(UUID id) {
        readAccess();
        Bed bed = requireIncludingArchived(id, false);
        long activeAssignments = assignments.countByBedIdAndStatus(id, "ACTIVE");
        long historicalAssignments = assignments.countByBedId(id);
        long historicalPrices = prices.countByOrganizationIdAndServiceKindAndServiceId(
                bed.getOrganizationId(), "IPD_BED", id);
        boolean occupiedOrReserved = Set.of("OCCUPIED", "RESERVED").contains(Objects.toString(bed.getStatus(), ""));
        boolean operationalLock = Set.of("MAINTENANCE", "CLEANING").contains(Objects.toString(bed.getStatus(), ""));
        boolean validPlacement = hasValidPlacement(bed);
        boolean statusBlocked = activeAssignments > 0 || occupiedOrReserved || operationalLock;
        boolean removeBlocked = statusBlocked || operationalLock || !validPlacement;
        var statusChecks = List.of(
                new DependencyCheckResponse("Active assignments", activeAssignments, activeAssignments > 0,
                        activeAssignments > 0 ? "Release active assignments before deactivating this bed." : "No active assignments."),
                new DependencyCheckResponse("Occupied/reserved state", occupiedOrReserved ? 1 : 0, occupiedOrReserved,
                        occupiedOrReserved ? "Resolve occupancy or reservation before deactivating this bed." : "Bed is not occupied or reserved."),
                new DependencyCheckResponse("Maintenance/cleaning state", operationalLock ? 1 : 0, operationalLock,
                        operationalLock ? "Complete the maintenance/cleaning workflow before deactivating this bed." : "No maintenance or cleaning lock."));
        var removalChecks = List.of(
                new DependencyCheckResponse("Active assignments", activeAssignments, activeAssignments > 0,
                        activeAssignments > 0 ? "Active bed assignments block removal." : "No active assignments."),
                new DependencyCheckResponse("Reservation/occupancy", occupiedOrReserved ? 1 : 0, occupiedOrReserved,
                        occupiedOrReserved ? "Resolve the current reservation or occupancy first." : "No active reservation or occupancy."),
                new DependencyCheckResponse("Maintenance/operational lock", operationalLock ? 1 : 0, operationalLock,
                        operationalLock ? "Complete the maintenance/cleaning workflow before removal." : "No maintenance or cleaning lock."),
                new DependencyCheckResponse("Ward/Room relationship", validPlacement ? 1 : 0, !validPlacement,
                        validPlacement ? "Ward and Room placement is consistent." : "The Bed placement does not match an existing Ward and Room."),
                new DependencyCheckResponse("Historical assignments", historicalAssignments, false,
                        "Historical admission references are preserved."),
                new DependencyCheckResponse("Historical pricing/transactions", historicalPrices, false,
                        "Historical pricing and transaction references are preserved."));
        return new CatalogDependencyResponse("Bed", id, bed.getServiceCode(), bed.getBedNumber(),
                MasterRecordStatus.effective(bed.getActive() ? "ACTIVE" : "INACTIVE", bed.getDeletedAt()), bed.getStatus(),
                !statusBlocked, !removeBlocked, statusChecks, removalChecks);
    }
    @Transactional
    public BedResponse create(BedRequest request) {
        auth.requireRole("HOSPITAL_ADMIN"); validate(request);
        UUID setupId = facilitySetup.beginWrite();
        String status=request.status()==null ? "AVAILABLE" : request.status();
        if (!Set.of("AVAILABLE","MAINTENANCE").contains(status)) invalid("BED_INITIAL_STATUS_INVALID","Initial status must be AVAILABLE or MAINTENANCE");
        Bed bed=new Bed(); bed.setOrganizationId(auth.requireOrganizationId()); bed.setBranchId(auth.requireBranchId());
        bed.setCreatedBy(auth.currentUserId());
        bed.setFacilitySetupId(setupId);
        place(bed,request,null);
        unique(request.bedNumber(),null);
        BedMapper.apply(bed,request); bed.setWardId(placementWard(request));
        bed.setServiceCode(serviceCodes.next("BED"));
        bed.setStatus(status); bed.setCreatedAt(Instant.now());
        return save(bed,"BED_CREATE");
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
        boolean protectedState=assigned || Set.of("OCCUPIED","RESERVED","MAINTENANCE","CLEANING").contains(Objects.toString(bed.getStatus(),""));
        if (request.active() != null && !Objects.equals(request.active(), bed.getActive()))
            conflict("BED_STATUS_WORKFLOW_REQUIRED","Use the Change Configuration Status workflow and provide a reason");
        if (request.status() != null && !Objects.equals(request.status(), bed.getStatus()))
            conflict("BED_OCCUPANCY_WORKFLOW_REQUIRED","Occupancy changes must use the authorized assignment or maintenance workflow");
        if (protectedState && (moved || !Objects.equals(eligibility(bed.getEligibility()),eligibility(request.eligibility())) || !Objects.equals(bed.getBedType(),request.bedType())))
            conflict("BED_IN_USE","Assigned, occupied, reserved or operationally locked beds cannot be relocated or reclassified");
        if ((moved || !bed.getBedNumber().equals(request.bedNumber()) || !Objects.equals(bed.getBedType(),request.bedType())) && assignments.existsByBedId(id))
            conflict("BED_HISTORY_IMMUTABLE","Placement, number and type of a historically assigned bed cannot be changed");
        String status=bed.getStatus();
        place(bed,request,bed.getRoomId()); unique(request.bedNumber(),id);
        BedMapper.apply(bed,request); bed.setWardId(targetWard); bed.setStatus(status);
        return save(bed,"BED_UPDATE");
    }
    @Transactional
    public BedResponse changeStatus(UUID id, String status, String reason) {
        auth.requireRole("HOSPITAL_ADMIN");
        String normalizedReason = requireReason(reason);
        String requestedStatus = normalizeRequestedStatus(status);
        Bed bed = requireIncludingArchived(id, true);
        String oldConfigurationStatus = MasterRecordStatus.effective(
                bed.getActive() ? "ACTIVE" : "INACTIVE", bed.getDeletedAt());
        if (oldConfigurationStatus.equals(requestedStatus))
            conflict("BED_STATUS_UNCHANGED", "Bed is already in the requested status");
        if (!"ACTIVE".equals(requestedStatus)) {
            boolean hasActiveAssignment = assignments.existsByBedIdAndStatus(id, "ACTIVE");
            if (hasActiveAssignment
                    || Set.of("OCCUPIED", "RESERVED", "MAINTENANCE", "CLEANING")
                            .contains(Objects.toString(bed.getStatus(), "")))
                conflict("BED_IN_USE", "An occupied, reserved, assigned or operationally locked bed cannot be deactivated or archived");
        } else {
            BedRequest current = new BedRequest(bed.getRoomId(), bed.getWardId(), bed.getBedNumber(), bed.getBedType(),
                    null, bed.getEligibility(), equipment(bed.getEquipment()), bed.getNotes(), true, null);
            place(bed, current, bed.getRoomId());
        }
        Instant now = Instant.now();
        bed.setActive("ACTIVE".equals(requestedStatus));
        bed.setDeletedAt("ARCHIVED".equals(requestedStatus) ? now : null);
        bed.setUpdatedAt(now);
        Bed saved = repository.saveAndFlush(bed);
        audit.record(AuditService.AuditEntry.of("IPD", "BED_STATUS_CHANGED", "Bed", id)
                .withSnapshot(Map.of("configurationStatus", oldConfigurationStatus,
                                "occupancyStatus", Objects.toString(bed.getStatus(), "")),
                        Map.of("configurationStatus", requestedStatus, "occupancyStatus", Objects.toString(bed.getStatus(), ""),
                                "reason", normalizedReason)));
        facilitySetup.completeAutomaticallyIfReady(bed.getFacilitySetupId());
        return response(saved);
    }
    @Transactional
    public BedResponse changeMaintenanceStatus(UUID id, String status, String reason) {
        auth.requireRole("HOSPITAL_ADMIN");
        String normalizedReason = requireReason(reason);
        if (!"AVAILABLE".equals(status) && !"MAINTENANCE".equals(status))
            invalid("BED_MAINTENANCE_STATUS_INVALID", "Maintenance workflow supports AVAILABLE or MAINTENANCE");
        Bed bed = require(id, true);
        if (!bed.getActive()) conflict("BED_INACTIVE", "An inactive Bed cannot enter or leave maintenance");
        if (status.equals(bed.getStatus()))
            conflict("BED_MAINTENANCE_TRANSITION_INVALID", "Bed is already in the requested maintenance state");
        if (assignments.existsByBedIdAndStatus(id, "ACTIVE")
                || !Set.of("AVAILABLE", "MAINTENANCE").contains(Objects.toString(bed.getStatus(), "")))
            conflict("BED_MAINTENANCE_TRANSITION_INVALID", "Only an unassigned Available or Maintenance bed can change maintenance state");
        BedRequest current = new BedRequest(bed.getRoomId(), bed.getWardId(), bed.getBedNumber(), bed.getBedType(),
                null, bed.getEligibility(), equipment(bed.getEquipment()), bed.getNotes(), true, null);
        place(bed, current, bed.getRoomId());
        String oldStatus = bed.getStatus();
        bed.setStatus(status);
        Bed saved = repository.saveAndFlush(bed);
        audit.record(AuditService.AuditEntry.of("IPD", "BED_MAINTENANCE_STATUS_CHANGED", "Bed", id)
                .withSnapshot(Map.of("status", oldStatus),
                        Map.of("status", status, "reason", normalizedReason)));
        facilitySetup.completeAutomaticallyIfReady(bed.getFacilitySetupId());
        return response(saved);
    }
    @Transactional
    public BedResponse changeReservationStatus(UUID id, String status, String reason) {
        auth.requireRole("HOSPITAL_ADMIN");
        String normalizedReason = requireReason(reason);
        if (!Set.of("AVAILABLE", "RESERVED").contains(status)) {
            invalid("BED_RESERVATION_STATUS_INVALID", "Reservation workflow supports AVAILABLE or RESERVED");
        }
        Bed bed = require(id, true);
        if (!bed.getActive()) conflict("BED_INACTIVE", "An inactive Bed cannot be reserved");
        if (assignments.existsByBedIdAndStatus(id, "ACTIVE")) {
            conflict("BED_IN_USE", "Assigned beds cannot change reservation state");
        }
        if (!Set.of("AVAILABLE", "RESERVED").contains(Objects.toString(bed.getStatus(), ""))) {
            conflict("BED_RESERVATION_TRANSITION_INVALID",
                    "Only an Available or Reserved bed can change reservation state");
        }
        if (status.equals(bed.getStatus())) {
            conflict("BED_RESERVATION_TRANSITION_INVALID", "Bed is already in the requested reservation state");
        }
        String oldStatus = bed.getStatus();
        BedRequest current = new BedRequest(bed.getRoomId(), bed.getWardId(), bed.getBedNumber(), bed.getBedType(),
                null, bed.getEligibility(), equipment(bed.getEquipment()), bed.getNotes(), true, null);
        place(bed, current, bed.getRoomId());
        bed.setStatus(status);
        Bed saved = repository.saveAndFlush(bed);
        audit.record(AuditService.AuditEntry.of("IPD", "BED_RESERVATION_STATUS_CHANGED", "Bed", id)
                .withSnapshot(Map.of("status", oldStatus),
                        Map.of("status", status, "reason", normalizedReason)));
        facilitySetup.completeAutomaticallyIfReady(bed.getFacilitySetupId());
        return response(saved);
    }
    @Transactional
    public BedResponse delete(UUID id, String reason) {
        return changeStatus(id, "ARCHIVED", reason);
    }
    @Transactional
    public void hardDelete(UUID id) {
        auth.requireRole("HOSPITAL_ADMIN");
        Bed bed = requireIncludingArchived(id, true);
        if (!"ARCHIVED".equals(MasterRecordStatus.effective(
                bed.getActive() ? "ACTIVE" : "INACTIVE", bed.getDeletedAt()))) {
            conflict("BED_HARD_DELETE_ARCHIVED_ONLY", "Only archived beds can be permanently deleted");
        }
        if (assignments.countByBedId(id) > 0) {
            conflict("BED_HARD_DELETE_HAS_DEPENDENCIES",
                    "Historical bed assignments prevent permanently deleting this bed");
        }
        if (prices.countByOrganizationIdAndServiceKindAndServiceId(
                bed.getOrganizationId(), "IPD_BED", id) > 0) {
            conflict("BED_HARD_DELETE_HAS_HISTORY",
                    "Historical pricing references prevent permanently deleting this bed");
        }
        audit.record(AuditService.AuditEntry.of("IPD", "BED_HARD_DELETED", "Bed", id)
                .withSnapshot(Map.of("recordId", id.toString()),
                        Map.of("permanentDeletion", true)));
        repository.delete(bed);
        repository.flush();
        facilitySetup.completeAutomaticallyIfReady(bed.getFacilitySetupId());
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
            facilitySetup.requireRecordVisible(room.getFacilitySetupId(), room.getCreatedBy());
            if (!"ACTIVE".equals(room.getStatus())) conflict("ROOM_INACTIVE","Select an active room");
            if (request.wardId()!=null && !request.wardId().equals(room.getWardId())) invalid("BED_WARD_MISMATCH","Room must belong to the selected Ward");
            if (!request.roomId().equals(oldRoom)) {
                if (room.getCapacity()==null) conflict("ROOM_CAPACITY_REQUIRED","Configure room capacity before adding beds");
                if (repository.countByRoomIdAndDeletedAtIsNull(room.getId())>=room.getCapacity()) conflict("ROOM_CAPACITY_EXCEEDED","Room capacity has been reached");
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
        facilitySetup.requireRecordVisible(ward.getFacilitySetupId(), ward.getCreatedBy());
        if (!"ACTIVE".equals(ward.getStatus())) conflict("WARD_INACTIVE","Select an active Ward");
    }
    private UUID placementWard(BedRequest request) {
        if (request.wardId()!=null) return request.wardId();
        if (request.roomId()==null) { invalid("WARD_REQUIRED","Ward is required"); return null; }
        return rooms.findById(request.roomId()).orElseThrow(() -> new ResourceNotFoundException("ROOM_NOT_FOUND","Room not found")).getWardId();
    }
    private Bed require(UUID id, boolean lock) {
        Bed bed = requireIncludingArchived(id, lock);
        if (bed.getDeletedAt() != null) throw new ResourceNotFoundException("BED_NOT_FOUND","Bed not found");
        return bed;
    }
    private Bed requireIncludingArchived(UUID id, boolean lock) {
        Bed bed=(lock ? repository.findForUpdate(id) : repository.findById(id))
                .orElseThrow(() -> new ResourceNotFoundException("BED_NOT_FOUND","Bed not found"));
        scope(bed.getOrganizationId(),bed.getBranchId());
        facilitySetup.requireRecordVisible(bed.getFacilitySetupId(), bed.getCreatedBy());
        return bed;
    }
    private void scope(UUID org, UUID branch) {
        auth.requireOrganizationMatch(org);
        if (!auth.requireBranchId().equals(branch)) throw new AuthorizationException("BRANCH_ACCESS_DENIED","Bed inventory belongs to another branch");
    }
    private boolean hasValidPlacement(Bed bed) {
        if (bed.getWardId() == null) return false;
        Ward ward = wards.findById(bed.getWardId()).orElse(null);
        if (ward == null || ward.getDeletedAt() != null
                || !Objects.equals(ward.getOrganizationId(), bed.getOrganizationId())
                || !Objects.equals(ward.getBranchId(), bed.getBranchId())) return false;
        if (bed.getRoomId() == null) return true;
        Room room = rooms.findById(bed.getRoomId()).orElse(null);
        return room != null && room.getDeletedAt() == null
                && Objects.equals(room.getWardId(), bed.getWardId())
                && Objects.equals(room.getOrganizationId(), bed.getOrganizationId())
                && Objects.equals(room.getBranchId(), bed.getBranchId());
    }
    private void validate(BedRequest request) {
        if (request.bedNumber()==null || !request.bedNumber().matches("[A-Za-z0-9][A-Za-z0-9 _/-]{0,49}")) invalid("BED_NUMBER_INVALID","Use a valid bed number of at most 50 characters");
        if (!options.validType(request.bedType(), request.customBedType())) invalid("BED_TYPE_INVALID","Select a configured bed type or provide a valid custom type");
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
        audit.record(AuditService.AuditEntry.of("IPD",action,"Bed",bed.getId()));
        facilitySetup.completeAutomaticallyIfReady(bed.getFacilitySetupId());
        return response(bed);
    }
    private BedResponse response(Bed bed) {
        String ward=bed.getWardId()==null ? null : wards.findById(bed.getWardId()).map(entity -> entity.getName()).orElse(null);
        String room=bed.getRoomId()==null ? null : rooms.findById(bed.getRoomId()).map(entity -> entity.getRoomNumber()).orElse(null);
        return BedMapper.toResponse(bed).withPlacement(ward,room);
    }
    private static String normalizeRequestedStatus(String status) {
        String normalized = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("ACTIVE", "INACTIVE", "ARCHIVED").contains(normalized))
            invalid("BED_CONFIGURATION_STATUS_INVALID", "Select ACTIVE, INACTIVE or ARCHIVED");
        return normalized;
    }
    private static String normalizeFilter(String status) {
        String normalized = status == null || status.isBlank()
                ? "ACTIVE" : status.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("ACTIVE", "INACTIVE", "ARCHIVED", "ALL").contains(normalized))
            invalid("BED_CONFIGURATION_STATUS_FILTER_INVALID",
                    "Configuration status filter must be ACTIVE, INACTIVE, ARCHIVED or ALL");
        return normalized;
    }
    private static String eligibility(String value) { return value==null || value.isBlank() ? "ANY" : value; }
    private static String blank(String value) { return value==null || value.isBlank() ? null : value.trim(); }
    private static Set<String> equipment(String value) {
        return value == null || value.isBlank() ? Set.of()
                : Arrays.stream(value.split(",")).map(item -> item.trim()).filter(item -> !item.isEmpty())
                        .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }
    private static void invalid(String code,String message) { throw new BusinessValidationException(code,message); }
    private static void conflict(String code,String message) { throw new ConflictException(code,message); }
    private static String requireReason(String reason) {
        String normalized = reason == null ? "" : reason.trim();
        if (normalized.isEmpty() || normalized.length() > 500)
            invalid("REASON_REQUIRED", "A reason of 1 to 500 characters is required");
        return normalized;
    }
}
