package com.hms.modules.ipd.service;

import com.hms.common.exception.*;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.modules.audit.service.AuditService;
import com.hms.common.catalog.MasterRecordStatus;
import com.hms.common.code.ServiceCodeService;
import com.hms.modules.ipd.dto.request.RoomRequest;
import com.hms.modules.ipd.dto.request.BulkRoomRequest;
import com.hms.modules.ipd.dto.response.RoomResponse;
import com.hms.modules.ipd.dto.response.CatalogDependencyResponse;
import com.hms.modules.ipd.dto.response.DependencyCheckResponse;
import com.hms.modules.ipd.entity.*;
import com.hms.modules.ipd.mapper.RoomMapper;
import com.hms.modules.ipd.repository.*;
import com.hms.modules.pricing.repository.ServicePriceVersionRepository;
import com.hms.security.AuthorizationService;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Service
public class RoomService {
    private final RoomRepository repository;
    private final WardRepository wards;
    private final BedRepository beds;
    private final AuthorizationService auth;
    private final AuditService audit;
    private final ServiceCodeService serviceCodes;
    private final BedAssignmentRepository assignments;
    private final ServicePriceVersionRepository prices;
    private final FacilitySetupService facilitySetup;
    public RoomService(RoomRepository repository, WardRepository wards, AuthorizationService auth,
                       AuditService audit, BedRepository beds, ServiceCodeService serviceCodes,
                       BedAssignmentRepository assignments, ServicePriceVersionRepository prices,
                       FacilitySetupService facilitySetup) {
        this.repository = repository; this.wards = wards; this.auth = auth; this.audit = audit; this.beds = beds;
        this.serviceCodes = serviceCodes; this.assignments = assignments; this.prices = prices;
        this.facilitySetup = facilitySetup;
    }
    @Transactional(readOnly = true)
    public PageResponse<RoomResponse> list(UUID wardId, String status, int page, int size) {
        return list(wardId, status, null, null, page, size);
    }
    @Transactional(readOnly = true)
    public PageResponse<RoomResponse> list(UUID wardId, String status, String roomType, String search, int page, int size) {
        String filter = normalizeFilter(status);
        UUID branchId = auth.requireBranchId();
        UUID visibleCreator = facilitySetup.visibleCreator(branchId, true);
        return PageResponse.from(repository.searchByOrgAndBranch(auth.requireOrganizationId(), auth.requireBranchId(),
                wardId, filter,
                roomType == null || roomType.isBlank() ? null : roomType,
                search == null || search.isBlank() ? null : search.trim(),
                visibleCreator,
                PageRequests.of(page, size, Sort.by("roomNumber"))), this::response);
    }
    @Transactional(readOnly = true)
    public RoomResponse get(UUID id) {
        Room room = repository.findById(id).orElseThrow(() -> missing());
        scope(room.getOrganizationId(), room.getBranchId());
        facilitySetup.requireRecordVisible(room.getFacilitySetupId(), room.getCreatedBy());
        return response(room);
    }
    @Transactional(readOnly = true)
    public CatalogDependencyResponse dependencies(UUID id) {
        Room room = repository.findById(id).orElseThrow(() -> missing());
        scope(room.getOrganizationId(), room.getBranchId());
        facilitySetup.requireRecordVisible(room.getFacilitySetupId(), room.getCreatedBy());
        long bedCount = beds.countByRoomIdAndDeletedAtIsNull(id);
        long activeAssignments = assignments.countByRoomIdAndStatus(id, "ACTIVE");
        long reservedBeds = beds.countByRoomIdAndStatusAndDeletedAtIsNull(id, "RESERVED");
        long maintenanceBeds = beds.countByRoomIdAndStatusAndDeletedAtIsNull(id, "MAINTENANCE")
                + beds.countByRoomIdAndStatusAndDeletedAtIsNull(id, "CLEANING");
        long priceCount = prices.countByOrganizationIdAndServiceKindAndServiceId(
                room.getOrganizationId(), "IPD_ROOM", id);
        long occupiedBeds = beds.countByRoomIdAndStatusAndDeletedAtIsNull(id, "OCCUPIED");
        long blockingBeds = occupiedBeds + reservedBeds + maintenanceBeds;
        boolean hasBeds = blockingBeds > 0 || activeAssignments > 0;
        var statusChecks = java.util.List.of(
                new DependencyCheckResponse("Occupied/reserved/locked beds", blockingBeds, blockingBeds > 0,
                        blockingBeds > 0 ? "Resolve occupied, reserved or operationally locked beds before changing this room's status." : "No beds block this change."),
                new DependencyCheckResponse("Active assignments", activeAssignments, activeAssignments > 0,
                        activeAssignments > 0 ? "Release active assignments before deactivating this room." : "No active assignments."));
        var removalChecks = java.util.List.of(
                new DependencyCheckResponse("Occupied/reserved/locked beds", blockingBeds, blockingBeds > 0,
                        blockingBeds > 0 ? "Resolve occupied, reserved or operationally locked beds before archiving this room." : "No beds block archiving."),
                new DependencyCheckResponse("Active assignments", activeAssignments, activeAssignments > 0,
                        activeAssignments > 0 ? "Active bed assignments block room removal." : "No active assignments."),
                new DependencyCheckResponse("Reserved beds", reservedBeds, reservedBeds > 0,
                        reservedBeds > 0 ? "Resolve reservations before removal." : "No reserved beds."),
                new DependencyCheckResponse("Maintenance/cleaning beds", maintenanceBeds, maintenanceBeds > 0,
                        maintenanceBeds > 0 ? "Resolve operational locks before removal." : "No maintenance or cleaning locks."),
                new DependencyCheckResponse("Historical pricing", priceCount, false,
                        "Historical pricing records are preserved."));
        return new CatalogDependencyResponse("Room", id, room.getServiceCode(), room.getRoomNumber(),
                MasterRecordStatus.effective(room.getStatus(), room.getDeletedAt()), null,
                !hasBeds, !hasBeds, statusChecks, removalChecks);
    }
    @Transactional
    public RoomResponse create(RoomRequest request) {
        auth.requireRole("HOSPITAL_ADMIN");
        UUID setupId = facilitySetup.beginWrite();
        validate(request);
        UUID organization = auth.requireOrganizationId();
        UUID branch = auth.requireBranchId();
        // Every room-number writer locks the parent ward before checking uniqueness.
        Ward ward = activeWard(request.wardId());
        validateLocationConsistency(ward, request.location());
        if (repository.existsByWardIdAndRoomNumberIgnoreCase(request.wardId(), request.roomNumber())) duplicate();
        Room room = new Room();
        RoomMapper.apply(room, request);
        room.setServiceCode(serviceCodes.next("ROM"));
        room.setOrganizationId(organization); room.setBranchId(branch);
        room.setCreatedAt(Instant.now());
        room.setCreatedBy(auth.currentUserId());
        room.setFacilitySetupId(setupId);
        return save(room, "ROOM_CREATE");
    }
    @Transactional
    public java.util.List<RoomResponse> createBulk(BulkRoomRequest request) {
        auth.requireRole("HOSPITAL_ADMIN");
        UUID setupId = facilitySetup.beginWrite();
        UUID organization = auth.requireOrganizationId();
        UUID branch = auth.requireBranchId();
        Ward ward = activeWard(request.wardId());
        java.util.List<String> numbers = new java.util.ArrayList<>();
        for (int i = 0; i < request.count(); i++) {
            long sequence = (long) request.startingNumber() + i;
            String number = request.prefix().trim() + sequence;
            if (number.length() > 50) throw new ConflictException("INVALID_ROOM_NUMBER", "Generated room number exceeds 50 characters");
            numbers.add(number);
        }
        java.util.Set<String> normalized = new java.util.HashSet<>();
        for (String number : numbers) {
            String key = number.trim().toLowerCase(java.util.Locale.ROOT);
            if (!normalized.add(key) || repository.existsByWardIdAndRoomNumberIgnoreCase(request.wardId(), number))
                throw new ConflictException("ROOM_NUMBER_ALREADY_EXISTS", "A generated room number already exists in the ward: " + number);
        }
        java.util.List<RoomResponse> created = new java.util.ArrayList<>();
        for (String number : numbers) {
            Room room = new Room();
            RoomRequest single = new RoomRequest(request.wardId(), number, request.roomType(), request.status(),
                    null, request.location() == null || request.location().isBlank()
                            ? (ward.getBuilding() == null ? "Ward" : ward.getBuilding()) + " / Floor " + ward.getFloorNumber()
                            : request.location(),
                    request.capacity(), request.eligibility(), request.facilities(), request.notes());
            validate(single);
            RoomMapper.apply(room, single);
            room.setServiceCode(serviceCodes.next("ROM"));
            room.setOrganizationId(organization);
            room.setBranchId(branch);
            room.setCreatedAt(Instant.now());
            room.setCreatedBy(auth.currentUserId());
            room.setFacilitySetupId(setupId);
            if (room.getStatus() == null) room.setStatus("ACTIVE");
            room.setUpdatedAt(Instant.now());
            Room saved = repository.save(room);
            created.add(response(saved));
        }
        if (!created.isEmpty()) audit.record(AuditService.AuditEntry.of("IPD", "ROOMS_BULK_CREATED", "Ward", request.wardId()));
        facilitySetup.completeAutomaticallyIfReady(setupId);
        return java.util.List.copyOf(created);
    }
    @Transactional
    public RoomResponse update(UUID id, RoomRequest request) {
        auth.requireRole("HOSPITAL_ADMIN");
        validate(request);
        Room room = repository.findForUpdate(id).orElseThrow(() -> missing());
        scope(room.getOrganizationId(), room.getBranchId());
        facilitySetup.requireRecordVisible(room.getFacilitySetupId(), room.getCreatedBy());
        if (room.getDeletedAt() != null) throw missing();
        if (request.expectedUpdatedAt() != null && !request.expectedUpdatedAt().equals(room.getUpdatedAt()))
            throw new ConflictException("CONCURRENT_MODIFICATION", "Room changed since it was loaded; refresh before saving");
        if (request.status() != null && !Objects.equals(room.getStatus(), request.status()))
            throw new ConflictException("ROOM_STATUS_WORKFLOW_REQUIRED", "Use the Change Status workflow and provide a reason");
        boolean wardChanged = !room.getWardId().equals(request.wardId());
        if (wardChanged && beds.countByRoomIdAndDeletedAtIsNull(id) > 0)
            throw new ConflictException("ROOM_HAS_BEDS", "A room with configured beds cannot be moved to another ward");
        Ward ward = activeWard(request.wardId());
        validateLocationConsistency(ward, request.location());
        if (repository.existsByWardIdAndRoomNumberIgnoreCaseAndIdNot(request.wardId(), request.roomNumber(), id)) duplicate();
        if (request.capacity() < beds.countByRoomIdAndDeletedAtIsNull(id))
            throw new ConflictException("ROOM_CAPACITY_EXCEEDED", "Capacity cannot be below the configured bed count");
        String oldStatus = room.getStatus();
        RoomMapper.apply(room, request);
        if (request.status() == null) room.setStatus(oldStatus);
        return save(room, "ROOM_UPDATE");
    }
    @Transactional
    public RoomResponse changeStatus(UUID id, String status, String reason) {
        auth.requireRole("HOSPITAL_ADMIN");
        String normalizedReason = requireReason(reason);
        String requestedStatus = normalizeRequestedStatus(status);
        Room room = repository.findForUpdate(id).orElseThrow(() -> missing());
        scope(room.getOrganizationId(), room.getBranchId());
        facilitySetup.requireRecordVisible(room.getFacilitySetupId(), room.getCreatedBy());
        String oldStatus = MasterRecordStatus.effective(room.getStatus(), room.getDeletedAt());
        if (oldStatus.equals(requestedStatus))
            throw new ConflictException("ROOM_STATUS_UNCHANGED", "Room is already in the requested status");
        if ("ACTIVE".equals(requestedStatus)) {
            activeWard(room.getWardId());
        } else {
            long occupiedOrReserved = beds.countByRoomIdAndStatusAndDeletedAtIsNull(id, "OCCUPIED")
                    + beds.countByRoomIdAndStatusAndDeletedAtIsNull(id, "RESERVED");
            long operationalLocks = beds.countByRoomIdAndStatusAndDeletedAtIsNull(id, "MAINTENANCE")
                    + beds.countByRoomIdAndStatusAndDeletedAtIsNull(id, "CLEANING");
            if (assignments.countByRoomIdAndStatus(id, "ACTIVE") > 0 || occupiedOrReserved > 0 || operationalLocks > 0)
                throw new ConflictException("ROOM_HAS_ACTIVE_DEPENDENCIES",
                        "Resolve active assignments, occupied or reserved beds, and operational bed locks before changing this room's status.");
        }
        Instant now = Instant.now();
        room.setStatus(MasterRecordStatus.stored(requestedStatus));
        room.setDeletedAt("ARCHIVED".equals(requestedStatus) ? now : null);
        room.setUpdatedAt(now);
        Room saved = repository.save(room);
        audit.record(AuditService.AuditEntry.of("IPD", "ROOM_STATUS_CHANGED", "Room", id)
                .withSnapshot(java.util.Map.of("status", oldStatus),
                        java.util.Map.of("status", requestedStatus, "reason", normalizedReason)));
        facilitySetup.completeAutomaticallyIfReady(room.getFacilitySetupId());
        return response(saved);
    }
    @Transactional
    public RoomResponse delete(UUID id, String reason) {
        return changeStatus(id, "ARCHIVED", reason);
    }

    @Transactional
    public void hardDelete(UUID id) {
        auth.requireRole("HOSPITAL_ADMIN");
        Room room = repository.findForUpdate(id).orElseThrow(() -> missing());
        scope(room.getOrganizationId(), room.getBranchId());
        facilitySetup.requireRecordVisible(room.getFacilitySetupId(), room.getCreatedBy());
        if (!"ARCHIVED".equals(MasterRecordStatus.effective(room.getStatus(), room.getDeletedAt()))) {
            throw new ConflictException("ROOM_HARD_DELETE_ARCHIVED_ONLY", "Only archived rooms can be permanently deleted");
        }
        if (beds.countByRoomId(id) > 0) {
            throw new ConflictException("ROOM_HARD_DELETE_HAS_DEPENDENCIES",
                    "Remove all beds in this room before permanently deleting it");
        }
        if (prices.countByOrganizationIdAndServiceKindAndServiceId(
                room.getOrganizationId(), "IPD_ROOM", id) > 0) {
            throw new ConflictException("ROOM_HARD_DELETE_HAS_HISTORY",
                    "Historical pricing references prevent permanently deleting this room");
        }
        audit.record(AuditService.AuditEntry.of("IPD", "ROOM_HARD_DELETED", "Room", id)
                .withSnapshot(java.util.Map.of("recordId", id.toString()),
                        java.util.Map.of("permanentDeletion", true)));
        repository.delete(room);
        repository.flush();
        facilitySetup.completeAutomaticallyIfReady(room.getFacilitySetupId());
    }

    private RoomResponse save(Room room, String action) {
        if (room.getStatus() == null) room.setStatus("ACTIVE");
        room.setUpdatedAt(Instant.now());
        Room saved = repository.save(room);
        audit.record(AuditService.AuditEntry.of("IPD", action, "Room", saved.getId()));
        facilitySetup.completeAutomaticallyIfReady(room.getFacilitySetupId());
        return response(saved);
    }
    private Ward activeWard(UUID id) {
        Ward ward = wards.findForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("WARD_NOT_FOUND", "Ward not found"));
        scope(ward.getOrganizationId(), ward.getBranchId());
        facilitySetup.requireRecordVisible(ward.getFacilitySetupId(), ward.getCreatedBy());
        if (ward.getDeletedAt() != null) throw new ResourceNotFoundException("WARD_NOT_FOUND", "Ward not found");
        if (!"ACTIVE".equals(ward.getStatus())) throw new ConflictException("WARD_INACTIVE", "Select an active ward");
        return ward;
    }
    private void scope(UUID organization, UUID branch) {
        auth.requireOrganizationMatch(organization);
        if (!auth.requireBranchId().equals(branch))
            throw new AuthorizationException("BRANCH_ACCESS_DENIED", "Resource must belong to the assigned branch");
    }
    private static void validate(RoomRequest request) {
        if (request.capacity() == null || request.capacity() < 1 || request.capacity() > 50 || request.location() == null || request.location().isBlank())
            throw new ConflictException("ROOM_CONFIGURATION_REQUIRED", "Location and capacity from 1 to 50 are required");
        if (request.facilities() != null && !request.facilities().isBlank()) {
            var allowed = java.util.Set.of("OXYGEN", "AIR_CONDITIONING", "ATTACHED_BATHROOM", "PATIENT_MONITOR", "ISOLATION");
            if (!java.util.Arrays.stream(request.facilities().split(",", -1)).allMatch(allowed::contains))
                throw new ConflictException("INVALID_ROOM_FACILITY", "Unknown room facility");
        }
    }
    private static void validateLocationConsistency(Ward ward, String location) {
        if (ward == null || location == null) return;
        String normalized = location.toLowerCase(java.util.Locale.ROOT);
        java.util.regex.Matcher floor = java.util.regex.Pattern
                .compile("(?:floor\\s*[-:]?\\s*|first floor|second floor|third floor)")
                .matcher(normalized);
        if (!floor.find()) return;
        String matched = floor.group();
        Integer wardFloor = ward.getFloorNumber();
        if (wardFloor == null) return;
        if (matched.contains("first") && wardFloor != 1
                || matched.contains("second") && wardFloor != 2
                || matched.contains("third") && wardFloor != 3) {
            throw new ConflictException("ROOM_LOCATION_FLOOR_MISMATCH",
                    "Room location floor must match the selected ward floor");
        }
        java.util.regex.Matcher numeric = java.util.regex.Pattern.compile("floor\\s*[-:]?\\s*(\\d+)").matcher(normalized);
        if (numeric.find() && wardFloor != Integer.parseInt(numeric.group(1))) {
            throw new ConflictException("ROOM_LOCATION_FLOOR_MISMATCH",
                    "Room location floor must match the selected ward floor");
        }
    }
    private RoomResponse response(Room room) {
        return RoomMapper.toResponse(room).withBedCounts(
                beds.countByRoomIdAndDeletedAtIsNull(room.getId()),
                beds.countByRoomIdAndStatusAndDeletedAtIsNull(room.getId(), "AVAILABLE"),
                beds.countByRoomIdAndStatusAndDeletedAtIsNull(room.getId(), "OCCUPIED"),
                beds.countByRoomIdAndStatusAndDeletedAtIsNull(room.getId(), "RESERVED"),
                beds.countByRoomIdAndStatusAndDeletedAtIsNull(room.getId(), "MAINTENANCE")
                        + beds.countByRoomIdAndStatusAndDeletedAtIsNull(room.getId(), "CLEANING"));
    }
    private static String requireReason(String reason) {
        if (reason == null || reason.isBlank() || reason.trim().length() > 500)
            throw new BusinessValidationException("REASON_REQUIRED", "A reason of 1 to 500 characters is required");
        return reason.trim();
    }
    private static String normalizeRequestedStatus(String status) {
        String normalized = status == null ? "" : status.trim().toUpperCase(java.util.Locale.ROOT);
        if (!java.util.Set.of("ACTIVE", "INACTIVE", "ARCHIVED").contains(normalized))
            throw new BusinessValidationException("ROOM_STATUS_INVALID", "Select ACTIVE, INACTIVE or ARCHIVED");
        return normalized;
    }
    private static String normalizeFilter(String status) {
        String normalized = status == null || status.isBlank()
                ? "ACTIVE" : status.trim().toUpperCase(java.util.Locale.ROOT);
        if (!java.util.Set.of("ACTIVE", "INACTIVE", "ARCHIVED", "ALL").contains(normalized))
            throw new BusinessValidationException("ROOM_STATUS_FILTER_INVALID",
                    "Status filter must be ACTIVE, INACTIVE, ARCHIVED or ALL");
        return normalized;
    }
    private static ResourceNotFoundException missing() { return new ResourceNotFoundException("ROOM_NOT_FOUND", "Room not found"); }
    private static void duplicate() { throw new ConflictException("ROOM_NUMBER_ALREADY_EXISTS", "A room with this number already exists in the ward"); }
}
