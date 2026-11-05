package com.hms.roles.superadmin.hospitals;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.code.DisplayCodeService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.idempotency.IdempotencyService;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.roles.superadmin.company.entity.Company;
import com.hms.roles.superadmin.company.repository.CompanyRepository;
import com.hms.roles.superadmin.hospitals.dto.HospitalRegistrationRequest;
import com.hms.roles.superadmin.hospitals.dto.HospitalRegistrationResponse;
import com.hms.security.AuthorizationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HospitalRegistrationService {
    private final AuthorizationService authorization;
    private final IdempotencyService idempotency;
    private final OrganizationRepository organizations;
    private final CompanyRepository companies;
    private final DisplayCodeService displayCodes;
    private final AuditService audit;

    public HospitalRegistrationService(AuthorizationService authorization, IdempotencyService idempotency,
            OrganizationRepository organizations, CompanyRepository companies, DisplayCodeService displayCodes,
            AuditService audit) {
        this.authorization = authorization; this.idempotency = idempotency; this.organizations = organizations;
        this.companies = companies; this.displayCodes = displayCodes; this.audit = audit;
    }

    public HospitalRegistrationResponse register(String key, HospitalRegistrationRequest request) {
        authorization.requireRole("SUPER_ADMIN");
        var companyId = authorization.currentUser().companyId();
        if (companyId == null) throw new ConflictException("COMPANY_CONTEXT_REQUIRED", "Company context is required");
        return idempotency.executePlatform(key, "HOSPITAL_REGISTRATION", companyId, request,
                HospitalRegistrationResponse.class, () -> registerTransactional(companyId, request));
    }

    @Transactional
    protected HospitalRegistrationResponse registerTransactional(java.util.UUID companyId, HospitalRegistrationRequest request) {
        String email = request.officialEmail().trim().toLowerCase(java.util.Locale.ROOT);
        if (organizations.existsByCompanyIdAndEmailIgnoreCase(companyId, email))
            throw new ConflictException("HOSPITAL_EMAIL_ALREADY_EXISTS", "A hospital with this official email already exists");
        Company company = companies.findById(companyId).orElseThrow(() ->
                new ResourceNotFoundException("COMPANY_NOT_FOUND", "Company not found"));
        Organization organization = new Organization();
        organization.setCompany(company);
        organization.setName(request.hospitalName().trim());
        organization.setLegalName(request.hospitalName().trim());
        organization.setCode(displayCodes.next("hospital_code_seq", "HSP-"));
        organization.setEmail(email);
        organization.setPhone(request.contactNumber().trim());
        organization.setWebsite(blankToNull(request.website()));
        organization.setAddressLine1(request.address().trim());
        organization.setCity(request.city().trim()); organization.setState(request.state().trim());
        organization.setCountry(blankToDefault(request.country(), "India")); organization.setPostalCode(request.pinCode().trim());
        organization.setTimezone("Asia/Kolkata"); organization.setCurrencyCode("INR"); organization.setStatus("ACTIVE");
        organization.setHospitalType(request.hospitalType().trim()); organization.setEstablishedYear(request.establishedYear());
        organization.setGstin(blankToNull(request.gstin())); organization.setRegistrationNumber(blankToNull(request.licenseNumber()));
        organization.setOwnerName(request.ownerName().trim()); organization.setOwnerEmail(request.ownerEmail().trim().toLowerCase(java.util.Locale.ROOT));
        organization.setOwnerMobile(blankToNull(request.ownerMobile())); organization.setRegistrationNotes(blankToNull(request.notes()));
        organization.setSlug(com.hms.modules.organization.service.OrganizationService.slugify(request.hospitalName()));
        if (organizations.existsBySlug(organization.getSlug())) throw new ConflictException("HOSPITAL_SLUG_ALREADY_EXISTS", "A hospital with this name already exists");
        Organization saved = organizations.save(organization);
        if (audit != null) audit.record(AuditService.AuditEntry.of("ORGANIZATION", "HOSPITAL_REGISTERED", "Organization", saved.getId()));
        return new HospitalRegistrationResponse(saved.getId(), saved.getName(), saved.getCode(), "REGISTERED", "SETUP_PENDING", saved.getCreatedAt());
    }

    private static String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static String blankToDefault(String value, String fallback) { return value == null || value.isBlank() ? fallback : value.trim(); }
}
