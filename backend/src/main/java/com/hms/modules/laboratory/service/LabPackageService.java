package com.hms.modules.laboratory.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.modules.laboratory.dto.request.LabPackageCompositionRequest;
import com.hms.modules.laboratory.dto.request.LabPackageRequest;
import com.hms.modules.laboratory.dto.response.LabPackageCompositionResponse;
import com.hms.modules.laboratory.dto.response.LabPackageResponse;
import com.hms.modules.laboratory.entity.LabPackage;
import com.hms.modules.laboratory.entity.LabPackageCompositionItem;
import com.hms.modules.laboratory.entity.LabPackageCompositionVersion;
import com.hms.modules.laboratory.mapper.LabPackageMapper;
import com.hms.modules.laboratory.repository.LabPackageCompositionItemRepository;
import com.hms.modules.laboratory.repository.LabPackageCompositionVersionRepository;
import com.hms.modules.laboratory.repository.LabPackageRepository;
import com.hms.modules.laboratory.repository.LabTestMasterRepository;
import com.hms.security.AuthorizationService;
import org.springframework.data.domain.Pageable;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class LabPackageService {

    private static final String NOT_FOUND = "LAB_PACKAGE_NOT_FOUND";
    private static final String DUPLICATE_CODE = "LAB_PACKAGE_CODE_CONFLICT";
    private static final String AUDIT_MODULE = "LABORATORY";
    private static final String AUDIT_ENTITY = "LabPackage";

    private final LabPackageRepository packageRepository;
    private final LabPackageCompositionVersionRepository versionRepository;
    private final LabPackageCompositionItemRepository itemRepository;
    private final LabTestMasterRepository testRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final LabPackageMapper mapper;
    private final com.hms.modules.notification.service.NotificationService notifications;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    public LabPackageService(LabPackageRepository packageRepository,
            LabPackageCompositionVersionRepository versionRepository,
            LabPackageCompositionItemRepository itemRepository,
            LabTestMasterRepository testRepository,
            AuthorizationService authorizationService,
            AuditService auditService,
            LabPackageMapper mapper,
            com.hms.modules.notification.service.NotificationService notifications,
            org.springframework.jdbc.core.JdbcTemplate jdbc) {
        this.packageRepository = packageRepository;
        this.versionRepository = versionRepository;
        this.itemRepository = itemRepository;
        this.testRepository = testRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.mapper = mapper;
        this.notifications = notifications;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public PageResponse<LabPackageResponse> list(String status, int page, int size) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorizationService.requireOrganizationId();
        Pageable pageable = PageRequests.of(page, size);
        PageResponse<LabPackageResponse> response;
        if (status == null || status.isBlank()) {
            response = PageResponse.from(packageRepository.findByOrganizationId(organizationId, pageable),
                    mapper::toResponse);
        } else {
            response = PageResponse.from(packageRepository.findByOrganizationIdAndCatalogStatus(organizationId,
                    status.toUpperCase(), pageable), mapper::toResponse);
        }
        return response;
    }

    @Transactional(readOnly = true)
    public LabPackageResponse get(UUID id) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        LabPackage pack = require(id);
        authorizationService.requireOrganizationMatch(pack.getOrganizationId());
        return mapper.toResponse(pack);
    }

    @Transactional
    public LabPackageResponse create(LabPackageRequest request, LabPackageCompositionRequest composition) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorizationService.requireOrganizationId();
        if (packageRepository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, request.code())) {
            throw new ConflictException(DUPLICATE_CODE, "A laboratory package with this code already exists");
        }
        validateIncludedTests(organizationId, composition.testIds());
        LabPackage pack = new LabPackage();
        mapper.apply(pack, request);
        pack.setOrganizationId(organizationId);
        pack.setCreatedBy(authorizationService.currentUserId());
        pack.setUpdatedBy(authorizationService.currentUserId());
        LabPackage saved = packageRepository.save(pack);
        createCompositionVersion(saved, composition.testIds(), authorizationService.currentUserId(), true);
        publishPackageEvent(saved, "created");
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE, "LAB_PACKAGE_CREATE", AUDIT_ENTITY, saved.getId())
                .withOrganization(organizationId));
        return mapper.toResponse(saved);
    }

    @Transactional
    public LabPackageResponse update(UUID id, LabPackageRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        LabPackage pack = require(id);
        authorizationService.requireOrganizationMatch(pack.getOrganizationId());
        if (!pack.getCode().equalsIgnoreCase(request.code())
                && packageRepository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(pack.getOrganizationId(),
                        request.code(), id)) {
            throw new ConflictException(DUPLICATE_CODE, "A laboratory package with this code already exists");
        }
        mapper.apply(pack, request);
        pack.setUpdatedBy(authorizationService.currentUserId());
        LabPackage saved = packageRepository.save(pack);
        publishPackageEvent(saved, "updated");
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE, "LAB_PACKAGE_UPDATE", AUDIT_ENTITY, saved.getId())
                .withOrganization(pack.getOrganizationId()));
        return mapper.toResponse(saved);
    }

    @Transactional
    public LabPackageResponse setStatus(UUID id, String status) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        LabPackage pack = require(id);
        authorizationService.requireOrganizationMatch(pack.getOrganizationId());
        String normalized = (status == null ? "" : status.trim().toUpperCase());
        if (!"ACTIVE".equals(normalized) && !"INACTIVE".equals(normalized)) {
            throw new BusinessValidationException("LAB_PACKAGE_STATUS_INVALID", "Status must be ACTIVE or INACTIVE");
        }
        pack.setCatalogStatus(normalized);
        pack.setUpdatedBy(authorizationService.currentUserId());
        LabPackage saved = packageRepository.save(pack);
        publishPackageEvent(saved, "status changed to " + normalized);
        auditService.record(
                AuditService.AuditEntry.of(AUDIT_MODULE, "LAB_PACKAGE_STATUS_CHANGE", AUDIT_ENTITY, saved.getId())
                        .withOrganization(pack.getOrganizationId()));
        return mapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public LabPackageCompositionResponse getComposition(UUID packageId) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        LabPackage pack = require(packageId);
        authorizationService.requireOrganizationMatch(pack.getOrganizationId());
        LabPackageCompositionVersion version = versionRepository
                .findByPackageIdAndVersionNumber(packageId, pack.getCurrentCompositionVersion())
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND,
                        "Current package composition version not found"));
        List<LabPackageCompositionItem> items = itemRepository.findByCompositionVersionId(version.getId());
        return mapper.toCompositionResponse(version, items);
    }

    @Transactional
    public LabPackageCompositionResponse selectIncludedTests(UUID packageId, LabPackageCompositionRequest composition) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        LabPackage pack = require(packageId);
        authorizationService.requireOrganizationMatch(pack.getOrganizationId());
        validateIncludedTests(pack.getOrganizationId(), composition.testIds());
        Integer nextVersion = (pack.getCurrentCompositionVersion() == null ? 1 : pack.getCurrentCompositionVersion())
                + 1;
        createCompositionVersion(pack, composition.testIds(), authorizationService.currentUserId(), false);
        pack.setCurrentCompositionVersion(nextVersion);
        pack.setUpdatedBy(authorizationService.currentUserId());
        packageRepository.save(pack);
        publishPackageEvent(pack, "composition changed to version " + nextVersion);
        auditService.record(
                AuditService.AuditEntry.of(AUDIT_MODULE, "LAB_PACKAGE_COMPOSITION_CHANGE", AUDIT_ENTITY, packageId)
                        .withOrganization(pack.getOrganizationId()));
        return getComposition(packageId);
    }

    private LabPackage require(UUID id) {
        return packageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND, "Laboratory package not found"));
    }

    private void validateIncludedTests(UUID organizationId, List<UUID> testIds) {
        if (testIds == null || testIds.isEmpty()) {
            throw new BusinessValidationException("LAB_PACKAGE_COMPOSITION_EMPTY",
                    "A package must include at least one test");
        }
        if (testIds.size() != testIds.stream().distinct().count()) {
            throw new BusinessValidationException("LAB_PACKAGE_DUPLICATE_TEST",
                    "Duplicate test references are not permitted within one composition version");
        }
        for (UUID testId : testIds) {
            if (!Integer.valueOf(1).equals(jdbc.queryForObject(
                    "select count(*) from lab_test_masters where id=? and organization_id=? and status='ACTIVE'",
                    Integer.class, testId, organizationId))) {
                throw new BusinessValidationException("LAB_PACKAGE_TEST_INVALID",
                        "Included test is unavailable or not active in this hospital: " + testId);
            }
        }
    }

    private LabPackageCompositionVersion createCompositionVersion(LabPackage pack, List<UUID> testIds, UUID actorId,
            boolean initial) {
        Integer versionNumber = initial ? 1
                : (pack.getCurrentCompositionVersion() == null ? 1 : pack.getCurrentCompositionVersion() + 1);
        LabPackageCompositionVersion version = new LabPackageCompositionVersion();
        version.setPackageId(pack.getId());
        version.setVersionNumber(versionNumber);
        version.setCreatedBy(actorId);
        LabPackageCompositionVersion saved = versionRepository.save(version);
        List<LabPackageCompositionItem> items = testRepository.findAllById(testIds).stream()
                .filter(test -> pack.getOrganizationId().equals(test.getOrganizationId())
                        && "ACTIVE".equals(test.getStatus()))
                .map(test -> {
                    LabPackageCompositionItem item = new LabPackageCompositionItem();
                    item.setCompositionVersionId(saved.getId());
                    item.setTestId(test.getId());
                    item.setTestCodeSnapshot(test.getCode());
                    item.setTestNameSnapshot(test.getName());
                    return item;
                }).collect(Collectors.toList());
        if (items.isEmpty()) {
            throw new BusinessValidationException("LAB_PACKAGE_COMPOSITION_EMPTY", "No valid active tests to include");
        }
        itemRepository.saveAll(items);
        return saved;
    }

    private void publishPackageEvent(LabPackage pack, String action) {
        UUID organizationId = pack.getOrganizationId();
        String event = "lab-package:" + pack.getId() + ":" + pack.getUpdatedAt();
        if (jdbc.update("insert into laboratory_catalog_events(event_key) values(?) on conflict do nothing",
                event) == 0)
            return;
        var owners = jdbc.query("""
                select distinct ur.user_id from user_roles ur join roles r on r.id=ur.role_id
                where ur.organization_id=? and ur.status='ACTIVE' and r.code='HOSPITAL_OWNER'
                """, (rs, row) -> rs.getObject(1, UUID.class), organizationId);
        for (UUID owner : owners) {
            notifications.enqueue(new com.hms.modules.notification.event.NotificationEvent(
                    organizationId, null, owner, null, "LABORATORY_PACKAGE_CHANGED", "IN_APP", null, null,
                    java.util.Map.of("path", "/hospital-owner/laboratory-pricing"),
                    "Laboratory package updated", "A laboratory package was " + action + ". Review package pricing.",
                    null));
        }
    }
}
