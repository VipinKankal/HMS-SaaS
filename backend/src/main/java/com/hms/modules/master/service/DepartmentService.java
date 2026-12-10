package com.hms.modules.master.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.modules.master.dto.request.DepartmentRequest;
import com.hms.modules.master.dto.request.DepartmentStatusRequest;
import com.hms.modules.master.dto.response.DepartmentResponse;
import com.hms.modules.master.entity.Department;
import com.hms.modules.master.mapper.DepartmentMapper;
import com.hms.modules.master.repository.DepartmentRepository;

@Service
public class DepartmentService {

    private static final String NOT_FOUND_CODE = "DEPARTMENT_NOT_FOUND";
    private static final String DUPLICATE_CODE = "DEPARTMENT_CODE_CONFLICT";
    private static final String BRANCH_REQUIRED_CODE = "BRANCH_ID_REQUIRED";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String INACTIVE_STATUS = "INACTIVE";
    private static final String AUDIT_MODULE = "MASTER";
    private static final String AUDIT_ENTITY_TYPE = "Department";

    private final DepartmentRepository repository;
    private final BranchRepository branchRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public DepartmentService(DepartmentRepository repository,
            BranchRepository branchRepository,
            AuthorizationService authorizationService,
            AuditService auditService) {
        this.repository = repository;
        this.branchRepository = branchRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<DepartmentResponse> list(UUID branchId, String status, int page, int size) {
        requireViewAccess();
        UUID organizationId = authorizationService.hasRole("SUPER_ADMIN")
                ? null
                : authorizationService.requireOrganizationId();
        UUID scopedBranchId = resolveListBranch(branchId, organizationId);
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        Page<Department> results;
        if (authorizationService.hasRole("SUPER_ADMIN")) {
            results = status == null || status.isBlank()
                    ? repository.findByBranchId(scopedBranchId, pageRequest)
                    : repository.findByBranchIdAndStatus(scopedBranchId, status, pageRequest);
        } else {
            results = status == null || status.isBlank()
                    ? repository.findByOrganizationIdAndBranchId(
                            organizationId, scopedBranchId, pageRequest)
                    : repository.findByOrganizationIdAndBranchIdAndStatus(
                            organizationId, scopedBranchId, status, pageRequest);
        }
        return PageResponse.from(results, DepartmentMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponse> bookingOptions() {
        requireViewAccess();
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        java.util.Map<UUID, long[]> countsByDepartment = new java.util.HashMap<>();
        for (Object[] row : repository.findDoctorStatusCounts(organizationId, branchId)) {
            UUID departmentId = (UUID) row[0];
            String status = String.valueOf(row[1]).toUpperCase(java.util.Locale.ROOT);
            long count = ((Number) row[2]).longValue();
            long[] counts = countsByDepartment.computeIfAbsent(departmentId, ignored -> new long[2]);
            if ("ACTIVE".equals(status)) counts[0] = count;
            else if ("INACTIVE".equals(status)) counts[1] = count;
        }
        return repository.findBookingDepartments(organizationId, branchId)
                .stream()
                .map(department -> {
                    DepartmentResponse base = DepartmentMapper.toResponse(department);
                    long[] counts = countsByDepartment.getOrDefault(department.getId(), new long[2]);
                    return new DepartmentResponse(
                            base.id(), base.organizationId(), base.branchId(), base.name(), base.code(),
                            base.description(), base.status(), base.createdAt(), base.updatedAt(),
                            counts[0], counts[1]);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public DepartmentResponse get(UUID id) {
        requireViewAccess();
        return DepartmentMapper.toResponse(requireScoped(id));
    }

    @Transactional
    public DepartmentResponse create(DepartmentRequest request) {
        requireManagementAccess("DEPARTMENT_CREATE");
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        if (repository.existsByBranchIdAndCodeIgnoreCase(branchId, request.code())) {
            throw new ConflictException(DUPLICATE_CODE,
                    "A department with this code already exists in the branch");
        }
        Department entity = new Department();
        DepartmentMapper.apply(entity, request);
        entity.setOrganizationId(organizationId);
        entity.setBranchId(branchId);
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        Department saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "DEPARTMENT_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return DepartmentMapper.toResponse(saved);
    }

    @Transactional
    public DepartmentResponse update(UUID id, DepartmentRequest request) {
        requireManagementAccess("DEPARTMENT_UPDATE");
        Department entity = requireForMutation(id);
        if (repository.existsByBranchIdAndCodeIgnoreCaseAndIdNot(
                entity.getBranchId(), request.code(), id)) {
            throw new ConflictException(DUPLICATE_CODE,
                    "A department with this code already exists in the branch");
        }
        DepartmentMapper.apply(entity, request);
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        Department saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "DEPARTMENT_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return DepartmentMapper.toResponse(saved);
    }

    @Transactional
    public DepartmentResponse delete(UUID id) {
        requireManagementAccess("DEPARTMENT_ARCHIVE");
        Department entity = requireForMutation(id);
        entity.setStatus(INACTIVE_STATUS);
        entity.setUpdatedAt(Instant.now());
        Department saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "DEPARTMENT_DELETE", AUDIT_ENTITY_TYPE, saved.getId()));
        return DepartmentMapper.toResponse(saved);
    }

    @Transactional
    public DepartmentResponse changeStatus(UUID id, DepartmentStatusRequest request) {
        requireManagementAccess("DEPARTMENT_UPDATE");
        Department entity = requireForMutation(id);
        String status = request.status() == null ? null : request.status().trim().toUpperCase(java.util.Locale.ROOT);
        if (!DEFAULT_STATUS.equals(status) && !INACTIVE_STATUS.equals(status)) {
            throw new BusinessValidationException("DEPARTMENT_STATUS_INVALID", "Status must be ACTIVE or INACTIVE");
        }
        entity.setStatus(status);
        entity.setUpdatedAt(Instant.now());
        Department saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "DEPARTMENT_STATUS_CHANGE", AUDIT_ENTITY_TYPE, saved.getId()));
        return DepartmentMapper.toResponse(saved);
    }

    private static void applyDefaultStatus(Department entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private void requireViewAccess() {
        if (authorizationService.hasRole("SUPER_ADMIN")
                || authorizationService.hasRole("HOSPITAL_OWNER")
                || authorizationService.hasRole("HOSPITAL_ADMIN")) {
            return;
        }
        if (authorizationService.hasRole("RECEPTIONIST")
                || authorizationService.hasRole("DOCTOR")) {
            authorizationService.requirePermission("DEPARTMENT_VIEW");
            return;
        }
        throw new AuthorizationException("ACCESS_DENIED", "Department access is not available to this role");
    }

    private void requireManagementAccess(String permission) {
        authorizationService.requireAnyRole("SUPER_ADMIN", "HOSPITAL_OWNER", "HOSPITAL_ADMIN");
        authorizationService.requirePermission(permission);
    }

    private UUID resolveListBranch(UUID requestedBranchId, UUID organizationId) {
        if (authorizationService.hasRole("SUPER_ADMIN")) {
            if (requestedBranchId == null) {
                throw new BusinessValidationException(BRANCH_REQUIRED_CODE,
                        "The branchId query parameter is required");
            }
            return requestedBranchId;
        }
        if (authorizationService.hasRole("HOSPITAL_OWNER")) {
            UUID branchId = requestedBranchId;
            if (branchId == null) {
                branchId = authorizationService.currentUser().branch().orElse(null);
            }
            if (branchId == null) {
                throw new BusinessValidationException(BRANCH_REQUIRED_CODE,
                        "Select a branch to view its departments");
            }
            if (branchRepository.findByIdAndOrganizationId(branchId, organizationId).isEmpty()) {
                throw new ResourceNotFoundException("BRANCH_NOT_FOUND", "Branch not found");
            }
            return branchId;
        }
        UUID branchId = authorizationService.requireBranchId();
        if (branchId == null) {
            throw new BusinessValidationException(BRANCH_REQUIRED_CODE,
                    "An authorized branch context is required to view departments");
        }
        if (requestedBranchId != null && !requestedBranchId.equals(branchId)) {
            throw new AuthorizationException("BRANCH_ACCESS_DENIED",
                    "Departments can only be listed for the authorized branch");
        }
        return branchId;
    }

    private Department requireScoped(UUID id) {
        if (authorizationService.hasRole("SUPER_ADMIN")) {
            return repository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Department not found"));
        }
        UUID organizationId = authorizationService.requireOrganizationId();
        var department = authorizationService.hasRole("HOSPITAL_OWNER")
                ? repository.findByIdAndOrganizationId(id, organizationId)
                : repository.findByIdAndOrganizationIdAndBranchId(
                        id, organizationId, authorizationService.requireBranchId());
        return department
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Department not found"));
    }

    private Department requireForMutation(UUID id) {
        Department department = requireScoped(id);
        if (authorizationService.hasRole("SUPER_ADMIN")) {
            authorizationService.requireOrganizationMatch(department.getOrganizationId());
        }
        return department;
    }
}
