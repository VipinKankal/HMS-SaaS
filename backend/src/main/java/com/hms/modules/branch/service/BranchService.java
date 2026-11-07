package com.hms.modules.branch.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.branch.dto.request.BranchRequest;
import com.hms.modules.branch.dto.request.BranchStatusRequest;
import com.hms.modules.branch.dto.response.BranchResponse;
import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.entity.BranchSetting;
import com.hms.modules.branch.mapper.BranchMapper;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.modules.branch.repository.BranchSettingRepository;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.common.code.DisplayCodeService;
@Service
public class BranchService {

    private static final String NOT_FOUND_CODE = "BRANCH_NOT_FOUND";
    private static final String ORGANIZATION_NOT_FOUND_CODE = "ORGANIZATION_NOT_FOUND";
    private static final String DUPLICATE_CODE = "BRANCH_CODE_ALREADY_EXISTS";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_INACTIVE = "INACTIVE";
    private static final String AUDIT_MODULE = "BRANCH";
    private static final String AUDIT_ENTITY_TYPE = "Branch";

    private final BranchRepository repository;
    private final OrganizationRepository organizationRepository;
    private final BranchSettingRepository branchSettingRepository;
    private final com.hms.security.TenantAdministrationAccessService access;
    private final AuditService auditService;
    private final DisplayCodeService displayCodes;

    public BranchService(BranchRepository repository, OrganizationRepository organizationRepository,
                         BranchSettingRepository branchSettingRepository,
                         com.hms.security.TenantAdministrationAccessService access,
                         AuditService auditService, DisplayCodeService displayCodes) {
        this.repository = repository;
        this.organizationRepository = organizationRepository;
        this.branchSettingRepository = branchSettingRepository;
        this.access=access;
        this.auditService=auditService;
        this.displayCodes=displayCodes;
    }

    @Transactional(readOnly = true)
    public PageResponse<BranchResponse> list(UUID organizationId, String status, int page, int size) {
        access.permission("BRANCH_VIEW");
        if (organizationId==null) organizationId=access.currentOrganizationOrAll();
        if (organizationId!=null) access.requireOrganization(organizationId);
        else {
            UUID company=access.currentCompanyOrAll();
            if (company!=null) return PageResponse.from(repository.findByOrganizationCompanyId(company,PageRequests.of(page,size)),BranchMapper::toResponse);
        }
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, PropertyPaths.path(Branch::getName)));
        boolean hasStatus = status != null && !status.isBlank();
        Page<Branch> results;
        if (organizationId != null && hasStatus) {
            results = repository.findByOrganizationIdAndStatus(organizationId, status, pageable);
        } else if (organizationId != null) {
            results = repository.findByOrganizationId(organizationId, pageable);
        } else if (hasStatus) {
            results = repository.findByStatus(status, pageable);
        } else {
            results = repository.findAll(pageable);
        }
        return PageResponse.from(results, BranchMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public BranchResponse get(UUID id) {
        access.permission("BRANCH_VIEW");
        return BranchMapper.toResponse(require(id));
    }

    @Transactional
    public BranchResponse create(BranchRequest request) {
        access.permission("BRANCH_CREATE"); access.requireOrganization(request.organizationId());
        Organization organization = requireOrganization(request.organizationId());
        Branch entity = new Branch();
        BranchMapper.apply(entity, new BranchRequest(request.organizationId(), request.name(),
                displayCodes.next("branch_code_seq", "BRN-"), request.registrationNumber(), request.phone(), request.email(),
                request.addressLine1(), request.addressLine2(), request.city(), request.state(), request.country(),
                request.postalCode(), request.timezone(), request.status(), request.mainBranch()), organization);
        Branch saved = repository.save(entity);

        // Create default branch settings (Section 7: System creates Branch Settings with default configuration)
        BranchSetting settings = new BranchSetting();
        settings.setBranchId(saved.getId());
        settings.setTimezone("UTC");
        settings.setCreatedAt(Instant.now());
        settings.setUpdatedAt(Instant.now());
        branchSettingRepository.save(settings);

        if (auditService != null) {
            auditService.record(AuditService.AuditEntry.of(
                    AUDIT_MODULE, "BRANCH_CREATED", AUDIT_ENTITY_TYPE, saved.getId()));
        }
        return BranchMapper.toResponse(saved);
    }

    @Transactional
    public BranchResponse update(UUID id, BranchRequest request) {
        access.permission("BRANCH_UPDATE"); access.requireOrganization(request.organizationId());
        Branch entity = require(id);
        if (!entity.getOrganization().getId().equals(request.organizationId())) throw new com.hms.common.exception.BusinessValidationException("BRANCH_ORGANIZATION_IMMUTABLE","Branch cannot be moved between organizations");
        Organization organization = requireOrganization(request.organizationId());
        BranchMapper.apply(entity, new BranchRequest(request.organizationId(), request.name(), entity.getCode(),
                request.registrationNumber(), request.phone(), request.email(), request.addressLine1(), request.addressLine2(),
                request.city(), request.state(), request.country(), request.postalCode(), request.timezone(), request.status(),
                entity.isMainBranch()), organization);
        return BranchMapper.toResponse(repository.save(entity));
    }

    @Transactional
    public BranchResponse changeStatus(UUID id, BranchStatusRequest request) {
        access.permission("BRANCH_UPDATE");
        Branch entity = require(id);
        entity.setStatus(normalizeStatus(request.status()));
        Branch saved = repository.save(entity);
        if (auditService != null) {
            auditService.record(AuditService.AuditEntry.of(
                    AUDIT_MODULE, "BRANCH_STATUS_CHANGE", AUDIT_ENTITY_TYPE, saved.getId()));
        }
        return BranchMapper.toResponse(saved);
    }

    private static String normalizeStatus(String raw) {
        String status = raw == null ? null : raw.trim().toUpperCase(java.util.Locale.ROOT);
        if (!STATUS_ACTIVE.equals(status) && !STATUS_INACTIVE.equals(status)) {
            throw new BusinessValidationException("BRANCH_STATUS_INVALID", "Status must be ACTIVE or INACTIVE");
        }
        return status;
    }

    private Branch require(UUID id) {
        Branch branch=repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Branch not found"));
        access.requireOrganization(branch.getOrganization().getId()); return branch;
    }

    private Organization requireOrganization(UUID organizationId) {
        return organizationRepository.findById(organizationId).orElseThrow(() ->
                new ResourceNotFoundException(ORGANIZATION_NOT_FOUND_CODE, "Organization not found"));
    }
}
