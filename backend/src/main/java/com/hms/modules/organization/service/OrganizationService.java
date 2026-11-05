package com.hms.modules.organization.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.Locale;
import java.util.Set;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.roles.superadmin.company.entity.Company;
import com.hms.roles.superadmin.company.repository.CompanyRepository;
import com.hms.modules.organization.dto.request.OrganizationRequest;
import com.hms.modules.organization.dto.request.OrganizationStatusRequest;
import com.hms.modules.organization.dto.response.OrganizationResponse;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.mapper.OrganizationMapper;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.common.code.DisplayCodeService;
@Service
public class OrganizationService {

    private static final String NOT_FOUND_CODE = "ORGANIZATION_NOT_FOUND";
    private static final String COMPANY_NOT_FOUND_CODE = "COMPANY_NOT_FOUND";
    private static final String DUPLICATE_CODE = "ORGANIZATION_CODE_ALREADY_EXISTS";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_INACTIVE = "INACTIVE";
    private static final String AUDIT_MODULE = "ORGANIZATION";
    private static final String AUDIT_ENTITY_TYPE = "Organization";
    private static final Set<String> RESERVED_SLUGS = Set.of("admin", "api", "www");

    private final OrganizationRepository repository;
    private final CompanyRepository companyRepository;
    private final com.hms.security.TenantAdministrationAccessService access;
    private final AuditService auditService;
    private final DisplayCodeService displayCodes;

    public OrganizationService(OrganizationRepository repository, CompanyRepository companyRepository,
                               com.hms.security.TenantAdministrationAccessService access,
                               AuditService auditService, DisplayCodeService displayCodes) {
        this.repository = repository;
        this.companyRepository = companyRepository;
        this.access=access;
        this.auditService=auditService;
        this.displayCodes=displayCodes;
    }

    @Transactional(readOnly = true)
    public PageResponse<OrganizationResponse> list(UUID companyId, String status, int page, int size) {
        access.permission("ORGANIZATION_VIEW");
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, PropertyPaths.path(Organization::getName)));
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

    /** Internal routing helper; provisioning has already established platform authorization. */
    @Transactional(readOnly = true)
    public String slugFor(UUID id) {
        return repository.findById(id).map(organization -> organization.getSlug()).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Organization not found"));
    }

    @Transactional
    public OrganizationResponse create(OrganizationRequest request) {
        access.permission("ORGANIZATION_CREATE"); access.requireOrganizationCreation(request.companyId());
        Company company = requireCompany(request.companyId());
        Organization entity = new Organization();
        OrganizationMapper.apply(entity, new OrganizationRequest(request.companyId(), request.name(), request.name(),
                displayCodes.next("hospital_code_seq", "HSP-"), request.registrationNumber(), request.email(), request.phone(),
                request.addressLine1(), request.addressLine2(), request.city(), request.state(), request.country(),
                request.postalCode(), request.timezone(), request.currencyCode(), request.status()), company);
        entity.setSlug(uniqueSlug(slugify(request.name()), null));
        return OrganizationMapper.toResponse(repository.save(entity));
    }

    @Transactional
    public OrganizationResponse update(UUID id, OrganizationRequest request) {
        access.permission("ORGANIZATION_UPDATE");
        Organization entity = require(id);
        if (!entity.getCompany().getId().equals(request.companyId())) throw new com.hms.common.exception.BusinessValidationException("ORGANIZATION_COMPANY_IMMUTABLE","Organization cannot be moved between companies");
        Company company = requireCompany(request.companyId());
        OrganizationMapper.apply(entity, new OrganizationRequest(request.companyId(), request.name(), request.legalName(),
                entity.getCode(), request.registrationNumber(), request.email(), request.phone(), request.addressLine1(),
                request.addressLine2(), request.city(), request.state(), request.country(), request.postalCode(),
                request.timezone(), request.currencyCode(), request.status()), company);
        // Slugs are routing identities; retain them across ordinary organization edits.
        return OrganizationMapper.toResponse(repository.save(entity));
    }

    @Transactional
    public OrganizationResponse changeStatus(UUID id, OrganizationStatusRequest request) {
        access.permission("ORGANIZATION_UPDATE");
        Organization entity = require(id);
        entity.setStatus(normalizeStatus(request.status()));
        Organization saved = repository.save(entity);
        if (auditService != null) {
            auditService.record(AuditService.AuditEntry.of(
                    AUDIT_MODULE, "ORGANIZATION_STATUS_CHANGE", AUDIT_ENTITY_TYPE, saved.getId()));
        }
        return OrganizationMapper.toResponse(saved);
    }

    /**
     * Hard deletion is deliberately delegated to database referential integrity. A hospital with
     * any retained operational data (owners, invitations, branches, subscriptions, etc.) cannot
     * be removed; callers must not use this endpoint as a way to bypass tenant history.
     */
    @Transactional
    public void delete(UUID id, String confirmedOrganizationName) {
        access.requireSuperAdministrator();
        access.permission("ORGANIZATION_DELETE");
        Organization entity = require(id);
        if (!entity.getName().equals(confirmedOrganizationName)) {
            throw new BusinessValidationException("ORGANIZATION_DELETE_CONFIRMATION_MISMATCH",
                    "Type the selected hospital name exactly to confirm permanent deletion");
        }
        repository.delete(entity);
        repository.flush();
    }

    private static String normalizeStatus(String raw) {
        String status = raw == null ? null : raw.trim().toUpperCase(java.util.Locale.ROOT);
        if (!STATUS_ACTIVE.equals(status) && !STATUS_INACTIVE.equals(status)) {
            throw new BusinessValidationException("ORGANIZATION_STATUS_INVALID", "Status must be ACTIVE or INACTIVE");
        }
        return status;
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

    private String uniqueSlug(String slug, UUID existingId) {
        if (slug == null || slug.isBlank() || RESERVED_SLUGS.contains(slug)) {
            throw new BusinessValidationException("ORGANIZATION_SLUG_INVALID", "Hospital name produces a reserved or invalid login subdomain");
        }
        if (repository.existsBySlug(slug)) {
            throw new ConflictException("ORGANIZATION_SLUG_ALREADY_EXISTS", "Hospital login subdomain is already in use");
        }
        return slug;
    }

    public static String slugify(String value) {
        if (value == null) return null;
        String slug = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFKD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-").replaceAll("(^-+|-+$)", "");
        return slug.length() > 63 ? slug.substring(0, 63).replaceAll("-+$", "") : slug;
    }
}
