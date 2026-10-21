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
import com.hms.modules.ipd.dto.request.RoomRequest;
import com.hms.modules.ipd.dto.response.RoomResponse;
import com.hms.modules.ipd.entity.Room;
import com.hms.modules.ipd.entity.Ward;
import com.hms.modules.ipd.mapper.RoomMapper;
import com.hms.modules.ipd.repository.RoomRepository;
import com.hms.modules.ipd.repository.WardRepository;
@Service
public class RoomService {

    private static final String NOT_FOUND_CODE = "ROOM_NOT_FOUND";
    private static final String DUPLICATE_CODE = "ROOM_NUMBER_ALREADY_EXISTS";
    private static final String WARD_NOT_FOUND_CODE = "WARD_NOT_FOUND";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String AUDIT_MODULE = "IPD";
    private static final String AUDIT_ENTITY_TYPE = "Room";

    private final RoomRepository repository;
    private final WardRepository wardRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public RoomService(RoomRepository repository,
                       WardRepository wardRepository,
                       AuthorizationService authorizationService,
                       AuditService auditService) {
        this.repository = repository;
        this.wardRepository = wardRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<RoomResponse> list(UUID wardId, String status, int page, int size) {
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, PropertyPaths.path(Room::getRoomNumber)));
        boolean hasStatus = status != null && !status.isBlank();
        Page<Room> results;
        if (wardId != null && hasStatus) {
            results = repository.findByWardIdAndStatus(wardId, status, pageable);
        } else if (wardId != null) {
            results = repository.findByWardId(wardId, pageable);
        } else if (hasStatus) {
            results = repository.findByStatus(status, pageable);
        } else {
            results = repository.findAll(pageable);
        }
        return PageResponse.from(results, RoomMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public RoomResponse get(UUID id) {
        return RoomMapper.toResponse(require(id));
    }

    @Transactional
    public RoomResponse create(RoomRequest request) {
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        Ward ward = requireWard(request.wardId());
        authorizationService.requireOrganizationMatch(ward.getOrganizationId());
        if (repository.existsByWardIdAndRoomNumberIgnoreCase(request.wardId(), request.roomNumber())) {
            throw new ConflictException(DUPLICATE_CODE, "A room with this number already exists in the ward");
        }
        Room entity = new Room();
        RoomMapper.apply(entity, request);
        entity.setOrganizationId(organizationId);
        entity.setBranchId(branchId);
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        Room saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "ROOM_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return RoomMapper.toResponse(saved);
    }

    @Transactional
    public RoomResponse update(UUID id, RoomRequest request) {
        Room entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        Ward ward = requireWard(request.wardId());
        authorizationService.requireOrganizationMatch(ward.getOrganizationId());
        if (repository.existsByWardIdAndRoomNumberIgnoreCaseAndIdNot(
                request.wardId(), request.roomNumber(), id)) {
            throw new ConflictException(DUPLICATE_CODE, "A room with this number already exists in the ward");
        }
        RoomMapper.apply(entity, request);
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        Room saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "ROOM_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return RoomMapper.toResponse(saved);
    }

    private static void applyDefaultStatus(Room entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private Room require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Room not found"));
    }

    private Ward requireWard(UUID wardId) {
        return wardRepository.findById(wardId).orElseThrow(() ->
                new ResourceNotFoundException(WARD_NOT_FOUND_CODE, "Ward not found"));
    }
}
