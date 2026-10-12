package com.hms.branch;

import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.organization.Organization;
import com.hms.organization.OrganizationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class BranchService {

    private static final String NOT_FOUND_CODE = "BRANCH_NOT_FOUND";
    private static final String ORGANIZATION_NOT_FOUND_CODE = "ORGANIZATION_NOT_FOUND";
    private static final String DUPLICATE_CODE = "BRANCH_CODE_ALREADY_EXISTS";

    private final BranchRepository repository;
    private final OrganizationRepository organizationRepository;
    private final com.hms.common.security.TenantAdministrationAccessService access;

    public BranchService(BranchRepository repository, OrganizationRepository organizationRepository,
                         com.hms.common.security.TenantAdministrationAccessService access) {
        this.repository = repository;
        this.organizationRepository = organizationRepository;
        this.access=access;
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
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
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
        if (repository.existsByOrganizationIdAndCode(request.organizationId(), request.code())) {
            throw new ConflictException(DUPLICATE_CODE, "Branch code already exists for this organization");
        }
        Branch entity = new Branch();
        BranchMapper.apply(entity, request, organization);
        return BranchMapper.toResponse(repository.save(entity));
    }

    @Transactional
    public BranchResponse update(UUID id, BranchRequest request) {
        access.permission("BRANCH_UPDATE"); access.requireOrganization(request.organizationId());
        Branch entity = require(id);
        if (!entity.getOrganization().getId().equals(request.organizationId())) throw new com.hms.common.exception.BusinessValidationException("BRANCH_ORGANIZATION_IMMUTABLE","Branch cannot be moved between organizations");
        Organization organization = requireOrganization(request.organizationId());
        boolean duplicate = repository.findByOrganizationIdAndCode(request.organizationId(), request.code())
                .filter(existing -> !existing.getId().equals(id))
                .isPresent();
        if (duplicate) {
            throw new ConflictException(DUPLICATE_CODE, "Branch code already exists for this organization");
        }
        BranchMapper.apply(entity, request, organization);
        return BranchMapper.toResponse(repository.save(entity));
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
