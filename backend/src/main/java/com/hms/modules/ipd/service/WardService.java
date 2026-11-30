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
import com.hms.common.catalog.MasterRecordStatus;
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
    private final FacilitySetupService facilitySetup;

    public WardService(WardRepository repository,
                       AuthorizationService authorizationService,
                       AuditService auditService, ServiceCodeService serviceCodes,
                       com.hms.modules.ipd.repository.RoomRepository rooms,
                       BedRepository beds,
                       ServicePriceVersionRepository prices,
                       FacilitySetupService facilitySetup) {
        this.repository = repository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.serviceCodes = serviceCodes;
        this.rooms = rooms;
        this.beds = beds;
        this.prices = prices;
        this.facilitySetup = facilitySetup;
    }

    @Transactional(readOnly = true)
    public PageResponse<WardResponse> list(UUID branchId, String status, int page, int size) {
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC,
                PropertyPaths.path((Ward ward) -> ward.getName())));
        authorizationService.requireAnyRole("HOSPITAL_ADMIN", "DOCTOR", "RECEPTIONIST", "NURSE");
        UUID assigned = authorizationService.requireBranchId();
        if (branchId != null && !assigned.equals(branchId))
            throw new com.hms.common.exception.AuthorizationException("BRANCH_ACCESS_DENIED", "Ward belongs to another branch");
        UUID visibleCreator = facilitySetup.visibleCreator(assigned, true);
        String filter = normalizeFilter(status);
        return PageResponse.from(repository.searchByOrgAndBranch(
                authorizationService.requireOrganizationId(), assigned,
                filter, visibleCreator, pageable), WardMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public WardResponse get(UUID id) {
        Ward entity = require(id);
        scope(entity);
        facilitySetup.requireRecordVisible(entity.getFacilitySetupId(), entity.getCreatedBy());
        return WardMapper.toResponse(entity);
    }

    @Transactional
    public WardResponse create(WardRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        UUID setupId = facilitySetup.beginWrite();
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
        entity.setFacilitySetupId(setupId);
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        Ward saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "WARD_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        facilitySetup.completeAutomaticallyIfReady(setupId);
        return WardMapper.toResponse(saved);
    }

    @Transactional
    public WardResponse update(UUID id, WardRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        Ward entity = repository.findForUpdate(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Ward not found"));
        scope(entity);
        facilitySetup.requireRecordVisible(entity.getFacilitySetupId(), entity.getCreatedBy());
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
        facilitySetup.completeAutomaticallyIfReady(entity.getFacilitySetupId());
        return WardMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public CatalogDependencyResponse dependencies(UUID id) {
        Ward ward = require(id);
        scope(ward);
        facilitySetup.requireRecordVisible(ward.getFacilitySetupId(), ward.getCreatedBy());
        long roomCount = rooms.countByWardIdAndStatusAndDeletedAtIsNull(id, "ACTIVE");
        long occupiedBeds = beds.countByWardIdAndStatusAndDeletedAtIsNull(id, "OCCUPIED");
        long reservedBeds = beds.countByWardIdAndStatusAndDeletedAtIsNull(id, "RESERVED");
        long priceCount = prices.countByOrganizationIdAndServiceKindAndServiceId(
                ward.getOrganizationId(), "IPD_WARD", id);
        boolean hasRooms = roomCount > 0;
        boolean hasOccupiedOrReservedBeds = occupiedBeds + reservedBeds > 0;
        boolean hasDependents = hasRooms || hasOccupiedOrReservedBeds;
        var statusChecks = java.util.List.of(
                new DependencyCheckResponse("Active rooms", roomCount, hasRooms,
                        hasRooms ? "Deactivate active rooms before changing this ward's status." : "No active rooms block this change."),
                new DependencyCheckResponse("Occupied/reserved beds", occupiedBeds + reservedBeds,
                        hasOccupiedOrReservedBeds,
                        hasOccupiedOrReservedBeds ? "Resolve occupied or reserved beds before changing this ward's status." : "No occupied or reserved beds block this change."));
        var removalChecks = java.util.List.of(
                new DependencyCheckResponse("Active rooms", roomCount, hasRooms,
                        hasRooms ? "Deactivate active rooms before archiving this ward." : "No active rooms block archiving."),
                new DependencyCheckResponse("Occupied/reserved beds", occupiedBeds + reservedBeds,
                        hasOccupiedOrReservedBeds,
                        hasOccupiedOrReservedBeds ? "Resolve occupied or reserved beds before archiving this ward." : "No occupied or reserved beds block archiving."),
                new DependencyCheckResponse("Historical pricing", priceCount, false,
                        "Historical pricing records are preserved."));
        return new CatalogDependencyResponse("Ward", id, ward.getCode(), ward.getName(),
                MasterRecordStatus.effective(ward.getStatus(), ward.getDeletedAt()), null,
                !hasDependents, !hasDependents, statusChecks, removalChecks);
    }

    @Transactional
    public WardResponse changeStatus(UUID id, String status, String reason) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        requireReason(reason);
        String requestedStatus = normalizeRequestedStatus(status);
        Ward ward = repository.findForUpdate(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Ward not found"));
        scope(ward);
        facilitySetup.requireRecordVisible(ward.getFacilitySetupId(), ward.getCreatedBy());
        String oldStatus = MasterRecordStatus.effective(ward.getStatus(), ward.getDeletedAt());
        if (oldStatus.equals(requestedStatus))
            throw new ConflictException("WARD_STATUS_UNCHANGED", "Ward is already in the requested status");
        if (!"ACTIVE".equals(requestedStatus)) {
            long activeRooms = rooms.countByWardIdAndStatusAndDeletedAtIsNull(id, "ACTIVE");
            long occupiedOrReservedBeds = beds.countByWardIdAndStatusAndDeletedAtIsNull(id, "OCCUPIED")
                    + beds.countByWardIdAndStatusAndDeletedAtIsNull(id, "RESERVED");
            if (activeRooms > 0 || occupiedOrReservedBeds > 0)
                throw new ConflictException("WARD_HAS_ACTIVE_DEPENDENCIES",
                        activeRooms > 0 ? "Deactivate active rooms before changing this ward's status."
                                : "Resolve occupied or reserved beds before changing this ward's status.");
        }
        Instant now = Instant.now();
        ward.setStatus(MasterRecordStatus.stored(requestedStatus));
        ward.setDeletedAt("ARCHIVED".equals(requestedStatus) ? now : null);
        ward.setUpdatedAt(now);
        Ward saved = repository.save(ward);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "WARD_STATUS_CHANGED", AUDIT_ENTITY_TYPE, id)
                .withSnapshot(java.util.Map.of("status", oldStatus),
                        java.util.Map.of("status", requestedStatus, "reason", reason.trim())));
        facilitySetup.completeAutomaticallyIfReady(ward.getFacilitySetupId());
        return WardMapper.toResponse(saved);
    }

    @Transactional
    public WardResponse delete(UUID id, String reason) {
        return changeStatus(id, "ARCHIVED", reason);
    }

    @Transactional
    public void hardDelete(UUID id) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        Ward ward = repository.findForUpdate(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Ward not found"));
        scope(ward);
        facilitySetup.requireRecordVisible(ward.getFacilitySetupId(), ward.getCreatedBy());
        if (!"ARCHIVED".equals(MasterRecordStatus.effective(ward.getStatus(), ward.getDeletedAt()))) {
            throw new ConflictException("WARD_HARD_DELETE_ARCHIVED_ONLY", "Only archived wards can be permanently deleted");
        }
        if (rooms.countByWardId(id) > 0 || beds.countByWardId(id) > 0) {
            throw new ConflictException("WARD_HARD_DELETE_HAS_DEPENDENCIES",
                    "Remove all rooms and beds in this ward before permanently deleting it");
        }
        if (prices.countByOrganizationIdAndServiceKindAndServiceId(
                    ward.getOrganizationId(), "IPD_WARD", id) > 0
                || prices.countIpdCategoryPricingByWardId(ward.getOrganizationId(), id) > 0) {
            throw new ConflictException("WARD_HARD_DELETE_HAS_HISTORY",
                    "Historical pricing references prevent permanently deleting this ward");
        }
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "WARD_HARD_DELETED", AUDIT_ENTITY_TYPE, id)
                .withSnapshot(java.util.Map.of("recordId", id.toString()),
                        java.util.Map.of("permanentDeletion", true)));
        repository.delete(ward);
        repository.flush();
        facilitySetup.completeAutomaticallyIfReady(ward.getFacilitySetupId());
    }

    private static String normalizeRequestedStatus(String status) {
        String normalized = status == null ? "" : status.trim().toUpperCase(java.util.Locale.ROOT);
        if (!java.util.Set.of("ACTIVE", "INACTIVE", "ARCHIVED").contains(normalized))
            throw new com.hms.common.exception.BusinessValidationException(
                    "WARD_STATUS_INVALID", "Select ACTIVE, INACTIVE or ARCHIVED");
        return normalized;
    }

    private static String normalizeFilter(String status) {
        String normalized = status == null || status.isBlank()
                ? "ACTIVE" : status.trim().toUpperCase(java.util.Locale.ROOT);
        if (!java.util.Set.of("ACTIVE", "INACTIVE", "ARCHIVED", "ALL").contains(normalized))
            throw new com.hms.common.exception.BusinessValidationException(
                    "WARD_STATUS_FILTER_INVALID", "Status filter must be ACTIVE, INACTIVE, ARCHIVED or ALL");
        return normalized;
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
