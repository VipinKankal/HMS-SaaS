package com.hms.organization;

import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.company.Company;
import com.hms.company.CompanyRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class OrganizationService {

    private static final String NOT_FOUND_CODE = "ORGANIZATION_NOT_FOUND";
    private static final String COMPANY_NOT_FOUND_CODE = "COMPANY_NOT_FOUND";
    private static final String DUPLICATE_CODE = "ORGANIZATION_CODE_ALREADY_EXISTS";

    private final OrganizationRepository repository;
    private final CompanyRepository companyRepository;
    private final com.hms.common.security.TenantAdministrationAccessService access;

    public OrganizationService(OrganizationRepository repository, CompanyRepository companyRepository,
                               com.hms.common.security.TenantAdministrationAccessService access) {
        this.repository = repository;
        this.companyRepository = companyRepository;
        this.access=access;
    }

    @Transactional(readOnly = true)
    public PageResponse<OrganizationResponse> list(UUID companyId, String status, int page, int size) {
        access.permission("ORGANIZATION_VIEW");
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        UUID own=access.currentOrganizationOrAll();
        if (own!=null) {
            Organization organization=require(own);
            if (companyId!=null && !companyId.equals(organization.getCompany().getId())) throw new com.hms.common.exception.AuthorizationException("COMPANY_ACCESS_DENIED","Company access denied");
            var matches=status==null || status.equals(organization.getStatus()) ? java.util.List.of(organization) : java.util.List.<Organization>of();
            return PageResponse.from(new org.springframework.data.domain.PageImpl<>(pageable.getPageNumber()==0 ? matches : java.util.List.of(),pageable,matches.size()),OrganizationMapper::toResponse);
        }
        if (companyId==null) companyId=access.currentCompanyOrAll(); else access.requireCompany(companyId);
        boolean hasStatus = status != null && !status.isBlank();
        Page<Organization> results;
        if (companyId != null && hasStatus) {
            results = repository.findByCompanyIdAndStatus(companyId, status, pageable);
        } else if (companyId != null) {
            results = repository.findByCompanyId(companyId, pageable);
        } else if (hasStatus) {
            results = repository.findByStatus(status, pageable);
        } else {
            results = repository.findAll(pageable);
        }
        return PageResponse.from(results, OrganizationMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public OrganizationResponse get(UUID id) {
        access.permission("ORGANIZATION_VIEW");
        return OrganizationMapper.toResponse(require(id));
    }

    @Transactional
    public OrganizationResponse create(OrganizationRequest request) {
        access.permission("ORGANIZATION_CREATE"); access.requireOrganizationCreation(request.companyId());
        Company company = requireCompany(request.companyId());
        if (repository.existsByCompanyIdAndCode(request.companyId(), request.code())) {
            throw new ConflictException(DUPLICATE_CODE, "Organization code already exists for this company");
        }
        Organization entity = new Organization();
        OrganizationMapper.apply(entity, request, company);
        return OrganizationMapper.toResponse(repository.save(entity));
    }

    @Transactional
    public OrganizationResponse update(UUID id, OrganizationRequest request) {
        access.permission("ORGANIZATION_UPDATE");
        Organization entity = require(id);
        if (!entity.getCompany().getId().equals(request.companyId())) throw new com.hms.common.exception.BusinessValidationException("ORGANIZATION_COMPANY_IMMUTABLE","Organization cannot be moved between companies");
        Company company = requireCompany(request.companyId());
        boolean duplicate = repository.findByCompanyIdAndCode(request.companyId(), request.code())
                .filter(existing -> !existing.getId().equals(id))
                .isPresent();
        if (duplicate) {
            throw new ConflictException(DUPLICATE_CODE, "Organization code already exists for this company");
        }
        OrganizationMapper.apply(entity, request, company);
        return OrganizationMapper.toResponse(repository.save(entity));
    }

    private Organization require(UUID id) {
        access.requireOrganization(id);
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Organization not found"));
    }

    private Company requireCompany(UUID companyId) {
        return companyRepository.findById(companyId).orElseThrow(() ->
                new ResourceNotFoundException(COMPANY_NOT_FOUND_CODE, "Company not found"));
    }
}
