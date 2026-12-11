package com.hms.modules.organization.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;

import java.util.UUID;
import java.util.Locale;
import java.util.Set;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.modules.organization.dto.request.OrganizationRequest;
import com.hms.modules.organization.dto.request.OrganizationStatusRequest;
import com.hms.modules.organization.dto.response.OrganizationResponse;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.mapper.OrganizationMapper;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.common.code.DisplayCodeService;
import com.hms.modules.patientbilling.service.PaymentMethodService;

@Service
public class OrganizationService {

    private static final String NOT_FOUND_CODE = "ORGANIZATION_NOT_FOUND";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_INACTIVE = "INACTIVE";
    private static final String AUDIT_MODULE = "ORGANIZATION";
    private static final String AUDIT_ENTITY_TYPE = "Organization";
    private static final Set<String> RESERVED_SLUGS = Set.of("admin", "api", "www");

    private final OrganizationRepository repository;
    private final com.hms.security.TenantAdministrationAccessService access;
    private final AuditService auditService;
    private final DisplayCodeService displayCodes;
    private final PaymentMethodService paymentMethodService;
    private final String hospitalLoginUrlTemplate;

    public OrganizationService(OrganizationRepository repository,
            com.hms.security.TenantAdministrationAccessService access,
            AuditService auditService, DisplayCodeService displayCodes, PaymentMethodService paymentMethodService,
            @Value("${hms.tenant.login-url-template:http://{slug}.vishukankal.com/login}") String hospitalLoginUrlTemplate) {
        this.repository = repository;
        this.access = access;
        this.auditService = auditService;
        this.displayCodes = displayCodes;
        this.paymentMethodService = paymentMethodService;
        if (!hospitalLoginUrlTemplate.contains("{slug}")) {
            throw new IllegalArgumentException("Tenant login URL template must contain {slug}");
        }
        this.hospitalLoginUrlTemplate = hospitalLoginUrlTemplate;
    }

    @Transactional(readOnly = true)
    public PageResponse<OrganizationResponse> list(String status, int page, int size) {
        access.permission("ORGANIZATION_VIEW");
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        UUID own = access.currentOrganizationOrAll();
        if (own != null) {
            Organization organization = require(own);
            var matches = status == null || status.equals(organization.getStatus()) ? java.util.List.of(organization)
                    : java.util.List.<Organization>of();
            return PageResponse.from(
                    new org.springframework.data.domain.PageImpl<>(
                            pageable.getPageNumber() == 0 ? matches : java.util.List.of(), pageable, matches.size()),
                    item -> response(item));
        }
        boolean hasStatus = status != null && !status.isBlank();
        Page<Organization> results;
        if (hasStatus) {
            results = repository.findByStatus(status, pageable);
        } else {
            results = repository.findAll(pageable);
        }
        return PageResponse.from(results, this::response);
    }

    @Transactional(readOnly = true)
    public OrganizationResponse get(UUID id) {
        access.permission("ORGANIZATION_VIEW");
        return response(require(id));
    }

    /**
     * Internal routing helper; provisioning has already established platform
     * authorization.
     */
    @Transactional(readOnly = true)
    public String slugFor(UUID id) {
        return repository.findById(id).map(organization -> organization.getSlug())
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Organization not found"));
    }

    @Transactional
    public OrganizationResponse create(OrganizationRequest request) {
        access.permission("ORGANIZATION_CREATE");
        Organization entity = new Organization();
        OrganizationMapper.apply(entity, request);
        entity.setCode(displayCodes.next("hospital_code_seq", "HSP-"));
        entity.setSlug(uniqueSlug(slugify(request.name()), null));
        Organization saved = repository.save(entity);
        paymentMethodService.ensureDefaultMethods(saved.getId());
        return response(saved);
    }

    @Transactional
    public OrganizationResponse update(UUID id, OrganizationRequest request) {
        access.permission("ORGANIZATION_UPDATE");
        Organization entity = require(id);
        OrganizationSnapshot before = OrganizationSnapshot.of(entity);
        validateEstablishedYear(entity, request.establishedYear());
        OrganizationMapper.apply(entity, request);
        Organization saved = repository.save(entity);
        if (auditService != null && !before.equals(OrganizationSnapshot.of(saved))) {
            auditService.record(AuditService.AuditEntry.of(
                    AUDIT_MODULE, "ORGANIZATION_UPDATED", AUDIT_ENTITY_TYPE, saved.getId())
                    .withSnapshot(before, OrganizationSnapshot.of(saved)));
        }
        return response(saved);
    }

    private static void validateEstablishedYear(Organization entity, Integer requestedYear) {
        if (requestedYear == null || requestedYear.equals(entity.getEstablishedYear())) return;
        int currentYear = java.time.Year.now().getValue();
        if (requestedYear < 1996 || requestedYear > currentYear) {
            throw new BusinessValidationException("ESTABLISHED_YEAR_INVALID",
                    "Established year must be between 1996 and " + currentYear);
        }
    }

    private record OrganizationSnapshot(String name, String legalName, String registrationNumber, String email,
            String phone, String addressLine1, String addressLine2, String city, String state, String country,
            String postalCode, String hospitalType, Integer establishedYear, String gstin, String website,
            String ownerName, String ownerMobile, String registrationNotes, String status) {
        private static OrganizationSnapshot of(Organization organization) {
            return new OrganizationSnapshot(organization.getName(), organization.getLegalName(),
                    organization.getRegistrationNumber(), organization.getEmail(), organization.getPhone(),
                    organization.getAddressLine1(), organization.getAddressLine2(), organization.getCity(),
                    organization.getState(), organization.getCountry(), organization.getPostalCode(),
                    organization.getHospitalType(), organization.getEstablishedYear(), organization.getGstin(),
                    organization.getWebsite(), organization.getOwnerName(), organization.getOwnerMobile(),
                    organization.getRegistrationNotes(), organization.getStatus());
        }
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
        return response(saved);
    }

    /**
     * Hard deletion is deliberately delegated to database referential integrity. A
     * hospital with
     * any retained operational data (owners, invitations, branches, subscriptions,
     * etc.) cannot
     * be removed; callers must not use this endpoint as a way to bypass tenant
     * history.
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
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Organization not found"));
    }

    private String uniqueSlug(String slug, UUID existingId) {
        if (slug == null || slug.isBlank() || RESERVED_SLUGS.contains(slug)) {
            throw new BusinessValidationException("ORGANIZATION_SLUG_INVALID",
                    "Hospital name produces a reserved or invalid login subdomain");
        }
        if (repository.existsBySlug(slug)) {
            throw new ConflictException("ORGANIZATION_SLUG_ALREADY_EXISTS",
                    "Hospital login subdomain is already in use");
        }
        return slug;
    }

    public static String slugify(String value) {
        if (value == null)
            return null;
        String slug = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFKD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-").replaceAll("(^-+|-+$)", "");
        return slug.length() > 63 ? slug.substring(0, 63).replaceAll("-+$", "") : slug;
    }

    public static String loginUrl(String template, String slug) {
        if (template == null || !template.contains("{slug}") || slug == null || slug.isBlank()) {
            throw new IllegalArgumentException("Tenant login URL template and organization slug are required");
        }
        return template.replace("{slug}", slug);
    }

    private OrganizationResponse response(Organization organization) {
        String hospitalUrl = organization.getSlug() == null || organization.getSlug().isBlank()
                ? null
                : loginUrl(hospitalLoginUrlTemplate, organization.getSlug());
        return OrganizationMapper.toResponse(organization, hospitalUrl);
    }
}
