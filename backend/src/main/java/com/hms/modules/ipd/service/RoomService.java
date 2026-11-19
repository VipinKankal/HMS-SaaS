package com.hms.modules.ipd.service;

import com.hms.common.exception.*;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.modules.audit.service.AuditService;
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
    public RoomService(RoomRepository repository, WardRepository wards, AuthorizationService auth,
                       AuditService audit, BedRepository beds, ServiceCodeService serviceCodes,
                       BedAssignmentRepository assignments, ServicePriceVersionRepository prices) {
        this.repository = repository; this.wards = wards; this.auth = auth; this.audit = audit; this.beds = beds;
        this.serviceCodes = serviceCodes; this.assignments = assignments; this.prices = prices;
    }
    @Transactional(readOnly = true)
    public PageResponse<RoomResponse> list(UUID wardId, String status, int page, int size) {
        return list(wardId, status, null, null, page, size);
    }
    @Transactional(readOnly = true)
    public PageResponse<RoomResponse> list(UUID wardId, String status, String roomType, String search, int page, int size) {
        return PageResponse.from(repository.searchByOrgAndBranch(auth.requireOrganizationId(), auth.requireBranchId(),
                wardId, status == null || status.isBlank() ? null : status,
                roomType == null || roomType.isBlank() ? null : roomType,
                search == null || search.isBlank() ? null : search.trim(),
                PageRequests.of(page, size, Sort.by("roomNumber"))), this::response);
    }
    @Transactional(readOnly = true)
    public RoomResponse get(UUID id) {
        Room room = repository.findById(id).orElseThrow(() -> missing());
        scope(room.getOrganizationId(), room.getBranchId());
        if (room.getDeletedAt() != null) throw missing();
        return response(room);
    }
    @Transactional(readOnly = true)
    public CatalogDependencyResponse dependencies(UUID id) {
        Room room = repository.findById(id).orElseThrow(() -> missing());
        scope(room.getOrganizationId(), room.getBranchId());
        if (room.getDeletedAt() != null) throw missing();
        long bedCount = beds.countByRoomIdAndDeletedAtIsNull(id);
        long activeAssignments = assignments.countByRoomIdAndStatus(id, "ACTIVE");
        long reservedBeds = beds.countByRoomIdAndStatusAndDeletedAtIsNull(id, "RESERVED");
        long maintenanceBeds = beds.countByRoomIdAndStatusAndDeletedAtIsNull(id, "MAINTENANCE")
                + beds.countByRoomIdAndStatusAndDeletedAtIsNull(id, "CLEANING");
        long priceCount = prices.countByOrganizationIdAndServiceKindAndServiceId(
                room.getOrganizationId(), "IPD_ROOM", id);
        boolean hasBeds = bedCount > 0;
        var statusChecks = java.util.List.of(
                new DependencyCheckResponse("Configured beds", bedCount, hasBeds,
                        hasBeds ? "Remove or relocate configured beds before deactivating this room." : "No beds block deactivation."),
                new DependencyCheckResponse("Active assignments", activeAssignments, activeAssignments > 0,
                        activeAssignments > 0 ? "Release active assignments before deactivating this room." : "No active assignments."));
        var removalChecks = java.util.List.of(
                new DependencyCheckResponse("Configured beds", bedCount, hasBeds,
                        hasBeds ? "Remove beds before removing this room." : "No configured beds are linked."),
                new DependencyCheckResponse("Active assignments", activeAssignments, activeAssignments > 0,
                        activeAssignments > 0 ? "Active bed assignments block room removal." : "No active assignments."),
                new DependencyCheckResponse("Reserved beds", reservedBeds, reservedBeds > 0,
                        reservedBeds > 0 ? "Resolve reservations before removal." : "No reserved beds."),
                new DependencyCheckResponse("Maintenance/cleaning beds", maintenanceBeds, maintenanceBeds > 0,
                        maintenanceBeds > 0 ? "Resolve operational locks before removal." : "No maintenance or cleaning locks."),
                new DependencyCheckResponse("Historical pricing", priceCount, false,
                        "Historical pricing records are preserved."));
        return new CatalogDependencyResponse("Room", id, room.getServiceCode(), room.getRoomNumber(),
                room.getStatus(), null, !hasBeds && activeAssignments == 0,
                !hasBeds && activeAssignments == 0, statusChecks, removalChecks);
    }
    @Transactional
    public RoomResponse create(RoomRequest request) {
        auth.requireRole("HOSPITAL_ADMIN");
        validate(request);
        UUID organization = auth.requireOrganizationId();
        UUID branch = auth.requireBranchId();
        // Every room-number writer locks the parent ward before checking uniqueness.
        activeWard(request.wardId());
        if (repository.existsByWardIdAndRoomNumberIgnoreCase(request.wardId(), request.roomNumber())) duplicate();
        Room room = new Room();
        RoomMapper.apply(room, request);
        room.setServiceCode(serviceCodes.next("ROM"));
        room.setOrganizationId(organization); room.setBranchId(branch);
        room.setCreatedAt(Instant.now());
        return save(room, "ROOM_CREATE");
    }
    @Transactional
    public java.util.List<RoomResponse> createBulk(BulkRoomRequest request) {
        auth.requireRole("HOSPITAL_ADMIN");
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
            if (room.getStatus() == null) room.setStatus("ACTIVE");
            room.setUpdatedAt(Instant.now());
            Room saved = repository.save(room);
            created.add(response(saved));
        }
        if (!created.isEmpty()) audit.record(AuditService.AuditEntry.of("IPD", "ROOMS_BULK_CREATED", "Ward", request.wardId()));
        return java.util.List.copyOf(created);
    }
    @Transactional
    public RoomResponse update(UUID id, RoomRequest request) {
        auth.requireRole("HOSPITAL_ADMIN");
        validate(request);
        Room room = repository.findForUpdate(id).orElseThrow(() -> missing());
        scope(room.getOrganizationId(), room.getBranchId());
        if (room.getDeletedAt() != null) throw missing();
        if (request.expectedUpdatedAt() != null && !request.expectedUpdatedAt().equals(room.getUpdatedAt()))
            throw new ConflictException("CONCURRENT_MODIFICATION", "Room changed since it was loaded; refresh before saving");
        if (request.status() != null && !Objects.equals(room.getStatus(), request.status()))
            throw new ConflictException("ROOM_STATUS_WORKFLOW_REQUIRED", "Use the Change Status workflow and provide a reason");
        boolean wardChanged = !room.getWardId().equals(request.wardId());
        if (wardChanged && beds.countByRoomIdAndDeletedAtIsNull(id) > 0)
            throw new ConflictException("ROOM_HAS_BEDS", "A room with configured beds cannot be moved to another ward");
        activeWard(request.wardId());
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
        if (!"ACTIVE".equals(status) && !"INACTIVE".equals(status))
            throw new BusinessValidationException("ROOM_STATUS_INVALID", "Select ACTIVE or INACTIVE");
        Room room = repository.findForUpdate(id).orElseThrow(() -> missing());
        scope(room.getOrganizationId(), room.getBranchId());
        if (room.getDeletedAt() != null) throw missing();
        if ("ACTIVE".equals(status)) activeWard(room.getWardId());
        else if (beds.existsByRoomIdAndDeletedAtIsNull(id))
            throw new ConflictException("ROOM_HAS_BEDS", "A room with configured beds cannot be deactivated");
        String oldStatus = room.getStatus();
        room.setStatus(status);
        room.setUpdatedAt(Instant.now());
        Room saved = repository.save(room);
        audit.record(AuditService.AuditEntry.of("IPD", "ROOM_STATUS_CHANGED", "Room", id)
                .withSnapshot(java.util.Map.of("status", oldStatus),
                        java.util.Map.of("status", status, "reason", normalizedReason)));
        return response(saved);
    }
    @Transactional
    public RoomResponse delete(UUID id, String reason) {
        auth.requireRole("HOSPITAL_ADMIN");
        String removalReason = requireReason(reason);
        Room room = repository.findForUpdate(id).orElseThrow(() -> missing());
        scope(room.getOrganizationId(), room.getBranchId());
        if (room.getDeletedAt() != null) throw missing();
        if (beds.existsByRoomIdAndDeletedAtIsNull(id))
            throw new ConflictException("ROOM_HAS_BEDS", "A room with beds cannot be deleted");
        String oldStatus = room.getStatus();
        room.setStatus("INACTIVE");
        room.setDeletedAt(Instant.now());
        room.setUpdatedAt(Instant.now());
        Room saved = repository.save(room);
        audit.record(AuditService.AuditEntry.of("IPD", "ROOM_DELETE", "Room", id)
                .withSnapshot(java.util.Map.of("status", oldStatus),
                        java.util.Map.of("status", "INACTIVE", "reason", removalReason)));
        return response(saved);
    }
    private RoomResponse save(Room room, String action) {
        if (room.getStatus() == null) room.setStatus("ACTIVE");
        room.setUpdatedAt(Instant.now());
        Room saved = repository.save(room);
        audit.record(AuditService.AuditEntry.of("IPD", action, "Room", saved.getId()));
        return response(saved);
    }
    private Ward activeWard(UUID id) {
        Ward ward = wards.findForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("WARD_NOT_FOUND", "Ward not found"));
        scope(ward.getOrganizationId(), ward.getBranchId());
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
    private static ResourceNotFoundException missing() { return new ResourceNotFoundException("ROOM_NOT_FOUND", "Room not found"); }
    private static void duplicate() { throw new ConflictException("ROOM_NUMBER_ALREADY_EXISTS", "A room with this number already exists in the ward"); }
}
