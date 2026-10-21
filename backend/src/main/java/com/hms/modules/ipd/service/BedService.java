package com.hms.modules.ipd.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.ipd.dto.request.BedRequest;
import com.hms.modules.ipd.dto.response.BedResponse;
import com.hms.modules.ipd.entity.Bed;
import com.hms.modules.ipd.entity.Room;
import com.hms.modules.ipd.mapper.BedMapper;
import com.hms.modules.ipd.repository.BedAssignmentRepository;
import com.hms.modules.ipd.repository.BedRepository;
import com.hms.modules.ipd.repository.RoomRepository;
@Service
public class BedService {

    private static final String NOT_FOUND_CODE = "BED_NOT_FOUND";
    private static final String DUPLICATE_CODE = "BED_NUMBER_ALREADY_EXISTS";
    private static final String ROOM_NOT_FOUND_CODE = "ROOM_NOT_FOUND";
    private static final String DEFAULT_STATUS = "AVAILABLE";
    private static final String OCCUPIED_STATUS = "OCCUPIED";
    private static final String ACTIVE_ASSIGNMENT_STATUS = "ACTIVE";
    private static final String AUDIT_MODULE = "IPD";
    private static final String AUDIT_ENTITY_TYPE = "Bed";

    private final BedRepository repository;
    private final RoomRepository roomRepository;
    private final BedAssignmentRepository bedAssignmentRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public BedService(BedRepository repository,
                      RoomRepository roomRepository,
                      BedAssignmentRepository bedAssignmentRepository,
                      AuthorizationService authorizationService,
                      AuditService auditService) {
        this.repository = repository;
        this.roomRepository = roomRepository;
        this.bedAssignmentRepository = bedAssignmentRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<BedResponse> list(UUID roomId, UUID wardId, String status, int page, int size) {
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, PropertyPaths.path(Bed::getBedNumber)));
        boolean hasStatus = status != null && !status.isBlank();
        Page<Bed> results;
        if (roomId != null && hasStatus) {
            results = repository.findByRoomIdAndStatus(roomId, status, pageable);
        } else if (roomId != null) {
            results = repository.findByRoomId(roomId, pageable);
        } else if (wardId != null && hasStatus) {
            results = repository.findByWardIdAndStatus(wardId, status, pageable);
        } else if (wardId != null) {
            results = repository.findByWardId(wardId, pageable);
        } else if (hasStatus) {
            results = repository.findByStatus(status, pageable);
        } else {
            results = repository.findAll(pageable);
        }
        return PageResponse.from(results, BedMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PageResponse<BedResponse> listAvailable(UUID roomId, UUID wardId, int page, int size) {
        return list(roomId, wardId, DEFAULT_STATUS, page, size);
    }

    @Transactional(readOnly = true)
    public BedResponse get(UUID id) {
        return BedMapper.toResponse(require(id));
    }

    @Transactional
    public BedResponse create(BedRequest request) {
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        Room room = requireRoom(request.roomId());
        authorizationService.requireOrganizationMatch(room.getOrganizationId());
        if (repository.existsByRoomIdAndBedNumberIgnoreCase(request.roomId(), request.bedNumber())) {
            throw new ConflictException(DUPLICATE_CODE, "A bed with this number already exists in the room");
        }
        Bed entity = new Bed();
        BedMapper.apply(entity, request);
        entity.setOrganizationId(organizationId);
        entity.setBranchId(branchId);
        entity.setRoomId(room.getId());
        entity.setWardId(request.wardId() != null ? request.wardId() : room.getWardId());
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        Bed saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "BED_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return BedMapper.toResponse(saved);
    }

    @Transactional
    public BedResponse update(UUID id, BedRequest request) {
        Bed entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        Room room = requireRoom(request.roomId());
        authorizationService.requireOrganizationMatch(room.getOrganizationId());
        if (repository.existsByRoomIdAndBedNumberIgnoreCaseAndIdNot(
                request.roomId(), request.bedNumber(), id)) {
            throw new ConflictException(DUPLICATE_CODE, "A bed with this number already exists in the room");
        }
        boolean occupied = bedAssignmentRepository.existsByBedIdAndStatus(id, ACTIVE_ASSIGNMENT_STATUS);
        if (occupied && request.status() != null && !request.status().isBlank()
                && !OCCUPIED_STATUS.equals(request.status())) {
            throw new ConflictException("BED_ALREADY_ASSIGNED",
                    "Bed status cannot be changed while an assignment is active");
        }
        BedMapper.apply(entity, request);
        serveStatus(entity, occupied);
        entity.setRoomId(room.getId());
        if (request.wardId() != null) {
            entity.setWardId(request.wardId());
        }
        entity.setUpdatedAt(Instant.now());
        Bed saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "BED_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return BedMapper.toResponse(saved);
    }

    private static void applyDefaultStatus(Bed entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private static void serveStatus(Bed entity, boolean occupied) {
        if (occupied) {
            entity.setStatus(OCCUPIED_STATUS);
        } else if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private Bed require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Bed not found"));
    }

    private Room requireRoom(UUID roomId) {
        return roomRepository.findById(roomId).orElseThrow(() ->
                new ResourceNotFoundException(ROOM_NOT_FOUND_CODE, "Room not found"));
    }
}
