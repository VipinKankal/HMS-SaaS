package com.hms.modules.ipd.service;

import com.hms.common.exception.*;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.modules.audit.service.AuditService;
import com.hms.common.code.ServiceCodeService;
import com.hms.modules.ipd.dto.request.RoomRequest;
import com.hms.modules.ipd.dto.request.BulkRoomRequest;
import com.hms.modules.ipd.dto.response.RoomResponse;
import com.hms.modules.ipd.entity.*;
import com.hms.modules.ipd.mapper.RoomMapper;
import com.hms.modules.ipd.repository.*;
import com.hms.security.AuthorizationService;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.UUID;

@Service
public class RoomService {
    private final RoomRepository repository;
    private final WardRepository wards;
    private final BedRepository beds;
    private final AuthorizationService auth;
    private final AuditService audit;
    private final ServiceCodeService serviceCodes;
    public RoomService(RoomRepository repository, WardRepository wards, AuthorizationService auth,
                       AuditService audit, BedRepository beds, ServiceCodeService serviceCodes) {
        this.repository = repository; this.wards = wards; this.auth = auth; this.audit = audit; this.beds = beds;
        this.serviceCodes = serviceCodes;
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
        if (!room.getWardId().equals(request.wardId()))
            throw new ConflictException("ROOM_WARD_IMMUTABLE", "A room cannot be moved to another ward");
        activeWard(request.wardId());
        if (repository.existsByWardIdAndRoomNumberIgnoreCaseAndIdNot(request.wardId(), request.roomNumber(), id)) duplicate();
        if (request.capacity() < beds.countByRoomId(id))
            throw new ConflictException("ROOM_CAPACITY_EXCEEDED", "Capacity cannot be below the configured bed count");
        // Conservative: configured beds, including cleaning/maintenance beds, block deactivation.
        if ("INACTIVE".equals(request.status()) && beds.existsByRoomId(id))
            throw new ConflictException("ROOM_HAS_BEDS", "A room with configured beds cannot be deactivated");
        RoomMapper.apply(room, request);
        return save(room, "ROOM_UPDATE");
    }
    @Transactional
    public RoomResponse delete(UUID id) {
        auth.requireRole("HOSPITAL_ADMIN");
        Room room = repository.findForUpdate(id).orElseThrow(() -> missing());
        scope(room.getOrganizationId(), room.getBranchId());
        if (room.getDeletedAt() != null) throw missing();
        if (beds.existsByRoomIdAndDeletedAtIsNull(id))
            throw new ConflictException("ROOM_HAS_BEDS", "A room with beds cannot be deleted");
        room.setStatus("INACTIVE");
        room.setDeletedAt(Instant.now());
        return save(room, "ROOM_DELETE");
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
        return RoomMapper.toResponse(room).withBedCounts(beds.countByRoomId(room.getId()),
                beds.countByRoomIdAndStatus(room.getId(), "AVAILABLE"), beds.countByRoomIdAndStatus(room.getId(), "OCCUPIED"));
    }
    private static ResourceNotFoundException missing() { return new ResourceNotFoundException("ROOM_NOT_FOUND", "Room not found"); }
    private static void duplicate() { throw new ConflictException("ROOM_NUMBER_ALREADY_EXISTS", "A room with this number already exists in the ward"); }
}
