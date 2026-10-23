package com.hms.roles.superadmin.company.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.roles.superadmin.company.dto.CompanyRequest;
import com.hms.roles.superadmin.company.dto.CompanyStatusRequest;
import com.hms.roles.superadmin.company.dto.CompanyResponse;
import com.hms.roles.superadmin.company.entity.Company;
import com.hms.roles.superadmin.company.mapper.CompanyMapper;
import com.hms.roles.superadmin.company.repository.CompanyRepository;
@Service
public class CompanyService {

    private static final String NOT_FOUND_CODE = "COMPANY_NOT_FOUND";
    private static final String DUPLICATE_CODE = "COMPANY_CODE_ALREADY_EXISTS";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_INACTIVE = "INACTIVE";
    private static final String AUDIT_MODULE = "COMPANY";
    private static final String AUDIT_ENTITY_TYPE = "Company";

    private final CompanyRepository repository;
    private final com.hms.security.PlatformAccessService access;
    private final com.hms.security.AuthorizationService authorization;
    private final AuditService auditService;

    public CompanyService(CompanyRepository repository, com.hms.security.PlatformAccessService access,
                          com.hms.security.AuthorizationService authorization,
                          AuditService auditService) {
        this.repository = repository;
        this.access=access;
        this.authorization=authorization;
        this.auditService=auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<CompanyResponse> list(String status, int page, int size) {
        access.requireAdministrator();
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, PropertyPaths.path(Company::getName)));
        UUID company=access.currentCompanyOrAll();
        if (company != null) {
            Company own=require(company);
            java.util.List<Company> matches=status==null || status.equals(own.getStatus()) ? java.util.List.of(own) : java.util.List.of();
            return PageResponse.from(new org.springframework.data.domain.PageImpl<>(pageable.getPageNumber()==0 ? matches : java.util.List.of(),pageable,matches.size()),CompanyMapper::toResponse);
        }
        Page<Company> results = status == null || status.isBlank()
                ? repository.findAll(pageable)
                : repository.findByStatus(status, pageable);
        return PageResponse.from(results, CompanyMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public CompanyResponse get(UUID id) {
        return CompanyMapper.toResponse(require(id));
    }

    /**
     * Resolves the company the authenticated principal is bound to (from the validated token).
     * For a platform super administrator this is the operator company created at bootstrap;
     * unlike {@link #list}, it returns exactly one company rather than all companies.
     */
    @Transactional(readOnly = true)
    public CompanyResponse current() {
        UUID companyId = authorization.currentUser().companyId();
        if (companyId == null) {
            throw new com.hms.common.exception.AuthorizationException("COMPANY_CONTEXT_REQUIRED",
                    "No company context is available");
        }
        return CompanyMapper.toResponse(require(companyId));
    }

    @Transactional
    public CompanyResponse create(CompanyRequest request) {
        access.requireSuperAdministrator();
        if (repository.existsByCode(request.code())) {
            throw new ConflictException(DUPLICATE_CODE, "Company code already exists");
        }
        Company entity = new Company();
        CompanyMapper.apply(entity, request);
        return CompanyMapper.toResponse(repository.save(entity));
    }

    @Transactional
    public CompanyResponse update(UUID id, CompanyRequest request) {
        Company entity = require(id);
        if (!Objects.equals(entity.getCode(), request.code()) && repository.existsByCode(request.code())) {
            throw new ConflictException(DUPLICATE_CODE, "Company code already exists");
        }
        CompanyMapper.apply(entity, request);
        return CompanyMapper.toResponse(repository.save(entity));
    }

    @Transactional
    public CompanyResponse changeStatus(UUID id, CompanyStatusRequest request) {
        Company entity = require(id);
        entity.setStatus(normalizeStatus(request.status()));
        Company saved = repository.save(entity);
        if (auditService != null) {
            auditService.record(AuditService.AuditEntry.of(
                    AUDIT_MODULE, "COMPANY_STATUS_CHANGE", AUDIT_ENTITY_TYPE, saved.getId()));
        }
        return CompanyMapper.toResponse(saved);
    }

    private static String normalizeStatus(String raw) {
        String status = raw == null ? null : raw.trim().toUpperCase(java.util.Locale.ROOT);
        if (!STATUS_ACTIVE.equals(status) && !STATUS_INACTIVE.equals(status)) {
            throw new BusinessValidationException("COMPANY_STATUS_INVALID", "Status must be ACTIVE or INACTIVE");
        }
        return status;
    }

    private Company require(UUID id) {
        access.requireCompany(id);
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Company not found"));
    }
}
