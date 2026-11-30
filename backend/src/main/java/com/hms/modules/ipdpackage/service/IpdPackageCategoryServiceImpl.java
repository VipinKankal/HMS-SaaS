package com.hms.modules.ipdpackage.service;

import com.hms.common.code.ServiceCodeService;
import com.hms.common.catalog.MasterRecordStatus;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.ipdpackage.dto.IpdPackageCategoryRequest;
import com.hms.modules.ipdpackage.dto.IpdPackageCategoryResponse;
import com.hms.modules.ipdpackage.dto.IpdPackageCategoryStatusRequest;
import com.hms.modules.ipdpackage.entity.IpdPackageCategory;
import com.hms.modules.ipdpackage.mapper.IpdPackageCategoryMapper;
import com.hms.modules.ipdpackage.repository.IpdPackageCategoryRepository;
import com.hms.security.AuthorizationService;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IpdPackageCategoryServiceImpl implements IpdPackageCategoryService {
    private static final String NOT_FOUND_CODE = "IPD_PACKAGE_CATEGORY_NOT_FOUND";
    private static final String NAME_CONFLICT_CODE = "IPD_PACKAGE_CATEGORY_NAME_CONFLICT";
    private static final String ACTIVE = "ACTIVE";
    private static final String INACTIVE = "INACTIVE";

    private final IpdPackageCategoryRepository repository;
    private final AuthorizationService authorization;
    private final AuditService audit;
    private final ServiceCodeService serviceCodes;

    public IpdPackageCategoryServiceImpl(
            IpdPackageCategoryRepository repository,
            AuthorizationService authorization,
            AuditService audit,
            ServiceCodeService serviceCodes) {
        this.repository = repository;
        this.authorization = authorization;
        this.audit = audit;
        this.serviceCodes = serviceCodes;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<IpdPackageCategoryResponse> list(String status, int page, int size) {
        authorization.requireRole("HOSPITAL_ADMIN");
        var pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        Page<IpdPackageCategory> result = repository.searchByStatus(
                authorization.requireOrganizationId(), authorization.requireBranchId(),
                normalizeFilter(status), pageable);
        return PageResponse.from(result, IpdPackageCategoryMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public IpdPackageCategoryResponse get(UUID id) {
        authorization.requireRole("HOSPITAL_ADMIN");
        return IpdPackageCategoryMapper.toResponse(require(id));
    }

    @Override
    @Transactional
    public IpdPackageCategoryResponse create(IpdPackageCategoryRequest request) {
        authorization.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorization.requireOrganizationId();
        UUID branchId = authorization.requireBranchId();
        ensureUniqueName(organizationId, branchId, request.name(), null);

        IpdPackageCategory category = new IpdPackageCategory();
        category.setOrganizationId(organizationId);
        category.setBranchId(branchId);
        category.setCode(serviceCodes.next("IPC"));
        category.setStatus(ACTIVE);
        category.setCreatedBy(authorization.currentUserId());
        IpdPackageCategoryMapper.apply(category, request);
        Instant now = Instant.now();
        category.setCreatedAt(now);
        category.setUpdatedAt(now);
        IpdPackageCategory saved = repository.save(category);
        audit.record(AuditService.AuditEntry.of(
                "IPD_PACKAGE", "IPD_PACKAGE_CATEGORY_CREATED", "IpdPackageCategory", saved.getId())
                .withOrganization(organizationId));
        return IpdPackageCategoryMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public IpdPackageCategoryResponse update(UUID id, IpdPackageCategoryRequest request) {
        authorization.requireRole("HOSPITAL_ADMIN");
        IpdPackageCategory category = require(id);
        if (category.getDeletedAt() != null) {
            throw new ConflictException("IPD_PACKAGE_CATEGORY_ARCHIVED", "Archived package categories cannot be edited");
        }
        ensureUniqueName(category.getOrganizationId(), category.getBranchId(), request.name(), id);
        IpdPackageCategoryMapper.apply(category, request);
        category.setUpdatedAt(Instant.now());
        IpdPackageCategory saved = repository.save(category);
        audit.record(AuditService.AuditEntry.of(
                "IPD_PACKAGE", "IPD_PACKAGE_CATEGORY_UPDATED", "IpdPackageCategory", saved.getId()));
        return IpdPackageCategoryMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public IpdPackageCategoryResponse changeStatus(UUID id, IpdPackageCategoryStatusRequest request) {
        authorization.requireRole("HOSPITAL_ADMIN");
        IpdPackageCategory category = requireForUpdate(id);
        if (request.reason() == null || request.reason().isBlank() || request.reason().trim().length() > 500) {
            throw new BusinessValidationException("REASON_REQUIRED", "A reason of 1 to 500 characters is required");
        }
        String oldStatus = MasterRecordStatus.effective(category.getStatus(), category.getDeletedAt());
        String requestedStatus = normalizeStatus(request.status());
        if (oldStatus.equals(requestedStatus)) {
            throw new ConflictException("IPD_PACKAGE_CATEGORY_STATUS_UNCHANGED", "Category is already in the requested status");
        }
        boolean inUse = "ARCHIVED".equals(requestedStatus)
                ? repository.hasPackages(category.getId(), category.getOrganizationId(), category.getBranchId())
                : !ACTIVE.equals(requestedStatus)
                        && repository.hasActivePackages(
                                category.getId(), category.getOrganizationId(), category.getBranchId());
        if (inUse) {
            throw new ConflictException("IPD_PACKAGE_CATEGORY_IN_USE",
                    "This category is referenced by IPD packages. Reassign or deactivate them first.");
        }
        Instant now = Instant.now();
        category.setStatus(MasterRecordStatus.stored(requestedStatus));
        category.setDeletedAt("ARCHIVED".equals(requestedStatus) ? now : null);
        category.setUpdatedAt(now);
        IpdPackageCategory saved = repository.save(category);
        audit.record(AuditService.AuditEntry.of(
                "IPD_PACKAGE", "IPD_PACKAGE_CATEGORY_STATUS_CHANGED", "IpdPackageCategory", saved.getId())
                .withSnapshot(java.util.Map.of("status", oldStatus),
                        java.util.Map.of("status", requestedStatus, "reason", request.reason().trim())));
        return IpdPackageCategoryMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public IpdPackageCategoryResponse delete(UUID id, String reason) {
        return changeStatus(id, new IpdPackageCategoryStatusRequest("ARCHIVED", reason));
    }

    @Override
    @Transactional
    public void hardDelete(UUID id) {
        authorization.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorization.requireOrganizationId();
        UUID branchId = authorization.requireBranchId();
        IpdPackageCategory category = requireForUpdate(id);
        if (!"ARCHIVED".equals(MasterRecordStatus.effective(category.getStatus(), category.getDeletedAt()))) {
            throw new ConflictException(
                    "IPD_PACKAGE_CATEGORY_HARD_DELETE_ARCHIVED_ONLY",
                    "Only archived IPD package categories can be permanently deleted");
        }
        if (repository.hasPackageHistory(category.getId(), organizationId, branchId)) {
            throw new ConflictException(
                    "IPD_PACKAGE_CATEGORY_HARD_DELETE_HAS_DEPENDENCIES",
                    "Package definitions or history still reference this category");
        }
        audit.record(AuditService.AuditEntry.of(
                "IPD_PACKAGE", "IPD_PACKAGE_CATEGORY_HARD_DELETED", "IpdPackageCategory", id)
                .withOrganization(organizationId)
                .withSnapshot(java.util.Map.of("code", category.getCode(), "name", category.getName()),
                        java.util.Map.of("permanentDeletion", true)));
        repository.delete(category);
        repository.flush();
    }

    private IpdPackageCategory require(UUID id) {
        return repository.findByIdAndOrganizationIdAndBranchId(
                        id, authorization.requireOrganizationId(), authorization.requireBranchId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        NOT_FOUND_CODE, "IPD package category not found"));
    }
    private IpdPackageCategory requireForUpdate(UUID id) {
        return repository.findForUpdate(id, authorization.requireOrganizationId(), authorization.requireBranchId())
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "IPD package category not found"));
    }

    private void ensureUniqueName(UUID organizationId, UUID branchId, String name, UUID excludedId) {
        boolean exists = excludedId == null
                ? repository.existsByOrganizationIdAndBranchIdAndNameIgnoreCaseAndDeletedAtIsNull(
                        organizationId, branchId, name.trim())
                : repository.existsByOrganizationIdAndBranchIdAndNameIgnoreCaseAndIdNotAndDeletedAtIsNull(
                        organizationId, branchId, name.trim(), excludedId);
        if (exists) {
            throw new ConflictException(NAME_CONFLICT_CODE,
                    "A package category with this name already exists in the branch");
        }
    }

    private static String normalizeStatus(String status) {
        String normalized = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        if (!ACTIVE.equals(normalized) && !INACTIVE.equals(normalized) && !"ARCHIVED".equals(normalized)) {
            throw new BusinessValidationException(
                    "IPD_PACKAGE_CATEGORY_STATUS_INVALID", "Status must be ACTIVE, INACTIVE or ARCHIVED");
        }
        return normalized;
    }
    private static String normalizeFilter(String status) {
        String normalized = status == null || status.isBlank()
                ? ACTIVE : status.trim().toUpperCase(Locale.ROOT);
        if (!java.util.Set.of(ACTIVE, INACTIVE, "ARCHIVED", "ALL").contains(normalized)) {
            throw new BusinessValidationException("IPD_PACKAGE_CATEGORY_FILTER_INVALID",
                    "Status filter must be ACTIVE, INACTIVE, ARCHIVED or ALL");
        }
        return normalized;
    }
}
