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
import com.hms.common.code.ServiceCodeService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.ipd.dto.request.WardRequest;
import com.hms.modules.ipd.dto.response.CatalogDependencyResponse;
import com.hms.modules.ipd.dto.response.DependencyCheckResponse;
import com.hms.modules.ipd.dto.response.WardResponse;
import com.hms.modules.ipd.entity.Ward;
import com.hms.modules.ipd.mapper.WardMapper;
import com.hms.modules.ipd.repository.BedRepository;
import com.hms.modules.ipd.repository.WardRepository;
import com.hms.modules.pricing.repository.ServicePriceVersionRepository;
@Service
public class WardService {

    private static final String NOT_FOUND_CODE = "WARD_NOT_FOUND";
    private static final String DUPLICATE_CODE = "WARD_CODE_ALREADY_EXISTS";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String AUDIT_MODULE = "IPD";
    private static final String AUDIT_ENTITY_TYPE = "Ward";

    private final WardRepository repository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final ServiceCodeService serviceCodes;
    private final com.hms.modules.ipd.repository.RoomRepository rooms;
    private final BedRepository beds;
    private final ServicePriceVersionRepository prices;

    public WardService(WardRepository repository,
                       AuthorizationService authorizationService,
                       AuditService auditService, ServiceCodeService serviceCodes,
                       com.hms.modules.ipd.repository.RoomRepository rooms,
                       BedRepository beds,
                       ServicePriceVersionRepository prices) {
        this.repository = repository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.serviceCodes = serviceCodes;
        this.rooms = rooms;
        this.beds = beds;
        this.prices = prices;
    }

    @Transactional(readOnly = true)
    public PageResponse<WardResponse> list(UUID branchId, String status, int page, int size) {
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC,
                PropertyPaths.path((Ward ward) -> ward.getName())));
        authorizationService.requireAnyRole("HOSPITAL_ADMIN", "DOCTOR", "RECEPTIONIST", "NURSE");
        UUID assigned = authorizationService.requireBranchId();
        if (branchId != null && !assigned.equals(branchId))
            throw new com.hms.common.exception.AuthorizationException("BRANCH_ACCESS_DENIED", "Ward belongs to another branch");
        return PageResponse.from(repository.searchByOrgAndBranch(
                authorizationService.requireOrganizationId(), assigned,
                status == null || status.isBlank() ? null : status, pageable), WardMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public WardResponse get(UUID id) {
        Ward entity = require(id);
        scope(entity);
        if (entity.getDeletedAt() != null) throw new ResourceNotFoundException(NOT_FOUND_CODE, "Ward not found");
        return WardMapper.toResponse(entity);
    }

    @Transactional
    public WardResponse create(WardRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        String code = serviceCodes.next("WRD");
        if (repository.existsByBranchIdAndCodeIgnoreCase(branchId, code)) {
            throw new ConflictException(DUPLICATE_CODE, "A ward with this code already exists in the branch");
        }
        Ward entity = new Ward();
        WardMapper.apply(entity, request);
        entity.setCode(code);
        entity.setOrganizationId(organizationId);
        entity.setBranchId(branchId);
        entity.setCreatedBy(authorizationService.currentUserId());
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        Ward saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "WARD_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return WardMapper.toResponse(saved);
    }

    @Transactional
    public WardResponse update(UUID id, WardRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        Ward entity = repository.findForUpdate(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Ward not found"));
        scope(entity);
        if (entity.getDeletedAt() != null) throw new ResourceNotFoundException(NOT_FOUND_CODE, "Ward not found");
        if (!java.util.Objects.equals(entity.getStatus(), request.status()))
            throw new ConflictException("WARD_STATUS_WORKFLOW_REQUIRED", "Use the Change Status workflow and provide a reason");
        if (request.code() != null && !entity.getCode().equalsIgnoreCase(request.code()))
            throw new ConflictException("WARD_CODE_IMMUTABLE", "Ward code cannot be changed");
        WardMapper.apply(entity, request);
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        Ward saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "WARD_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return WardMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public CatalogDependencyResponse dependencies(UUID id) {
        Ward ward = require(id);
        scope(ward);
        if (ward.getDeletedAt() != null) throw new ResourceNotFoundException(NOT_FOUND_CODE, "Ward not found");
        long roomCount = rooms.countByWardIdAndDeletedAtIsNull(id);
        long bedCount = beds.countByWardIdAndDeletedAtIsNull(id);
        long priceCount = prices.countByOrganizationIdAndServiceKindAndServiceId(
                ward.getOrganizationId(), "IPD_WARD", id);
        boolean hasRooms = roomCount > 0;
        boolean hasBeds = bedCount > 0;
        boolean hasDependents = hasRooms || hasBeds;
        var statusChecks = java.util.List.of(
                new DependencyCheckResponse("Rooms", roomCount, hasRooms,
                        hasRooms ? "Remove or relocate all rooms before deactivating this ward." : "No rooms block deactivation."),
                new DependencyCheckResponse("Beds", bedCount, hasBeds,
                        hasBeds ? "Remove or relocate all beds before deactivating this ward." : "No beds block deactivation."));
        var removalChecks = java.util.List.of(
                new DependencyCheckResponse("Rooms", roomCount, hasRooms,
                        hasRooms ? "Remove rooms before removing this ward." : "No rooms are linked."),
                new DependencyCheckResponse("Beds", bedCount, hasBeds,
                        hasBeds ? "Remove beds before removing this ward." : "No beds are linked."),
                new DependencyCheckResponse("Historical pricing", priceCount, false,
                        "Historical pricing records are preserved."));
        return new CatalogDependencyResponse("Ward", id, ward.getCode(), ward.getName(), ward.getStatus(), null,
                !hasDependents, !hasDependents, statusChecks, removalChecks);
    }

    @Transactional
    public WardResponse changeStatus(UUID id, String status, String reason) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        requireReason(reason);
        if (!"ACTIVE".equals(status) && !"INACTIVE".equals(status))
            throw new com.hms.common.exception.BusinessValidationException("WARD_STATUS_INVALID", "Select ACTIVE or INACTIVE");
        Ward ward = repository.findForUpdate(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Ward not found"));
        scope(ward);
        if (ward.getDeletedAt() != null) throw new ResourceNotFoundException(NOT_FOUND_CODE, "Ward not found");
        if ("INACTIVE".equals(status)
                && (rooms.existsByWardIdAndDeletedAtIsNull(id) || beds.countByWardIdAndDeletedAtIsNull(id) > 0))
            throw new ConflictException("WARD_HAS_DEPENDENTS", "A ward with configured rooms or beds cannot be deactivated");
        String oldStatus = ward.getStatus();
        ward.setStatus(status);
        ward.setUpdatedAt(Instant.now());
        Ward saved = repository.save(ward);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "WARD_STATUS_CHANGED", AUDIT_ENTITY_TYPE, id)
                .withSnapshot(java.util.Map.of("status", oldStatus),
                        java.util.Map.of("status", status, "reason", reason.trim())));
        return WardMapper.toResponse(saved);
    }

    @Transactional
    public WardResponse delete(UUID id, String reason) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        String removalReason = requireReason(reason);
        Ward ward = repository.findForUpdate(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Ward not found"));
        scope(ward);
        if (ward.getDeletedAt() != null) throw new ResourceNotFoundException(NOT_FOUND_CODE, "Ward not found");
        if (rooms.existsByWardIdAndDeletedAtIsNull(id) || beds.countByWardIdAndDeletedAtIsNull(id) > 0)
            throw new ConflictException("WARD_HAS_DEPENDENTS", "A ward with configured rooms or beds cannot be removed");
        Instant now = Instant.now();
        String oldStatus = ward.getStatus();
        ward.setStatus("INACTIVE");
        ward.setDeletedAt(now);
        ward.setUpdatedAt(now);
        Ward saved = repository.save(ward);
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE, "WARD_DELETE", AUDIT_ENTITY_TYPE, id)
                .withSnapshot(java.util.Map.of("status", oldStatus),
                        java.util.Map.of("status", "INACTIVE", "reason", removalReason)));
        return WardMapper.toResponse(saved);
    }

    private static String requireReason(String reason) {
        if (reason == null || reason.isBlank() || reason.trim().length() > 500)
            throw new com.hms.common.exception.BusinessValidationException(
                    "REASON_REQUIRED", "A reason of 1 to 500 characters is required");
        return reason.trim();
    }

    private static void applyDefaultStatus(Ward entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private Ward require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Ward not found"));
    }

    private void scope(Ward ward) {
        authorizationService.requireOrganizationMatch(ward.getOrganizationId());
        if (!authorizationService.requireBranchId().equals(ward.getBranchId()))
            throw new com.hms.common.exception.AuthorizationException("BRANCH_ACCESS_DENIED", "Ward belongs to another branch");
    }
}
