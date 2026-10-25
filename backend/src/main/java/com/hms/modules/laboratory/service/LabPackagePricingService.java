package com.hms.modules.laboratory.service;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.laboratory.entity.LabPackage;
import com.hms.modules.laboratory.entity.LabPackageCompositionVersion;
import com.hms.modules.laboratory.repository.LabPackageCompositionVersionRepository;
import com.hms.modules.laboratory.repository.LabPackagePriceRepository;
import com.hms.modules.laboratory.repository.LabPackageRepository;
import com.hms.modules.laboratory.dto.response.LabPackagePriceResponse;
import com.hms.modules.laboratory.mapper.LabPackagePriceMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class LabPackagePricingService {

    private static final String NOT_FOUND = "LAB_PACKAGE_NOT_FOUND";
    private static final String AUDIT_MODULE = "LABORATORY";

    private final LabPackageRepository packageRepository;
    private final LabPackageCompositionVersionRepository versionRepository;
    private final LabPackagePriceRepository priceRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final LabPackagePriceMapper mapper;
    private final JdbcTemplate jdbc;

    public LabPackagePricingService(LabPackageRepository packageRepository,
            LabPackageCompositionVersionRepository versionRepository,
            LabPackagePriceRepository priceRepository,
            AuthorizationService authorizationService,
            AuditService auditService,
            LabPackagePriceMapper mapper,
            JdbcTemplate jdbc) {
        this.packageRepository = packageRepository;
        this.versionRepository = versionRepository;
        this.priceRepository = priceRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.mapper = mapper;
        this.jdbc = jdbc;
    }

    private UUID owner() {
        authorizationService.requireRole("HOSPITAL_OWNER");
        return authorizationService.requireOrganizationId();
    }

    @Transactional(readOnly = true)
    public List<LabPackagePriceResponse> catalog(UUID branch, String search) {
        UUID org = owner();
        String pattern = "%" + (search == null ? "" : search.toLowerCase()) + "%";
        return jdbc.query("""
            select p.id, p.package_id, p.composition_version_id, p.branch_id, p.package_price, p.mrp,
            p.hospital_selling_price, p.effective_from, p.reason, p.status, p.version_number, p.created_by, p.created_at,
            pkg.code as package_code, pkg.name as package_name, cv.version_number as composition_version
            from lab_package_prices p
            join lab_packages pkg on pkg.id = p.package_id and pkg.organization_id = p.organization_id
            join lab_package_composition_versions cv on cv.id = p.composition_version_id
            where p.organization_id = ?
            and (?::uuid is null or p.branch_id = ?::uuid)
            and (lower(pkg.code) like ? or lower(pkg.name) like ?)
            order by pkg.name, p.effective_from desc
            """, (rs, n) -> mapper.toResponse(rs), org, branch, branch, pattern, pattern)
            .stream().collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public LabPackagePriceResponse getPrice(UUID priceId) {
        UUID org = owner();
        return priceRepository.findById(priceId)
                .filter(p -> org.equals(p.getOrganizationId()))
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("LAB_PACKAGE_PRICE_NOT_FOUND", "Laboratory package price not found"));
    }

    @Transactional
    public LabPackagePriceResponse publishPrice(com.hms.modules.laboratory.dto.request.LabPackagePriceRequest request) {
        UUID org = owner();
        if (request.packageId() == null || request.compositionVersion() == null) {
            throw new BusinessValidationException("LAB_PACKAGE_PRICE_INVALID", "Package and composition version are required");
        }
        LabPackage pack = packageRepository.findById(request.packageId())
                .filter(p -> org.equals(p.getOrganizationId()))
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND, "Laboratory package not found"));
        LabPackageCompositionVersion version = versionRepository.findByPackageIdAndVersionNumber(pack.getId(), request.compositionVersion())
                .orElseThrow(() -> new ResourceNotFoundException("LAB_PACKAGE_COMPOSITION_NOT_FOUND", "Package composition version not found"));
        if (request.branchId() != null && !Integer.valueOf(1).equals(jdbc.queryForObject(
                "select count(*) from branches where id=? and organization_id=?", Integer.class, request.branchId(), org))) {
            throw new AuthorizationException("LAB_BRANCH_ACCESS_DENIED", "Branch is unavailable in your hospital");
        }
        if (request.packagePrice() == null || request.packagePrice().signum() < 0) {
            throw new BusinessValidationException("LAB_PACKAGE_PRICE_INVALID", "Package price is required and must be nonnegative");
        }
        if (request.mrp() != null && request.mrp().signum() < 0) {
            throw new BusinessValidationException("LAB_PACKAGE_PRICE_INVALID", "MRP must be nonnegative");
        }
        if (request.hospitalSellingPrice() != null && request.hospitalSellingPrice().signum() < 0) {
            throw new BusinessValidationException("LAB_PACKAGE_PRICE_INVALID", "Hospital selling price must be nonnegative");
        }
        if (request.effectiveFrom() == null) {
            throw new BusinessValidationException("LAB_PACKAGE_PRICE_INVALID", "Effective date is required");
        }
        if (request.reason() == null || request.reason().isBlank() || request.reason().length() > 500) {
            throw new BusinessValidationException("LAB_PACKAGE_PRICE_INVALID", "Reason is required (maximum 500 characters)");
        }
        Integer next = priceRepository.nextVersionNumber(org, request.packageId(), version.getId(), request.branchId());
        String status = request.effectiveFrom().isAfter(Instant.now()) ? "SCHEDULED" : "PUBLISHED";
        var price = new com.hms.modules.laboratory.entity.LabPackagePrice();
        price.setId(java.util.UUID.randomUUID());
        price.setOrganizationId(org);
        price.setPackageId(pack.getId());
        price.setCompositionVersionId(version.getId());
        price.setBranchId(request.branchId());
        price.setPackagePrice(request.packagePrice());
        price.setMrp(request.mrp());
        price.setHospitalSellingPrice(request.hospitalSellingPrice());
        price.setEffectiveFrom(request.effectiveFrom());
        price.setReason(request.reason());
        price.setStatus(status);
        price.setVersionNumber(next);
        price.setCreatedBy(authorizationService.currentUserId());
        var saved = priceRepository.save(price);
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE, "LAB_PACKAGE_PRICE_PUBLISH", "LabPackagePrice", saved.getId()).withOrganization(org));
        return mapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<LabPackagePriceResponse> history(UUID packageId, Integer compositionVersion, UUID branch) {
        UUID org = owner();
        return priceRepository.findByPackageAndComposition(org, packageId, compositionVersion, branch).stream()
                .map(mapper::toResponse).collect(Collectors.toList());
    }

    public BigDecimal applicableRate(com.hms.modules.laboratory.dto.response.LabPackagePriceResponse price) {
        if (price == null) return null;
        return price.hospitalSellingPrice() != null ? price.hospitalSellingPrice() : price.packagePrice();
    }
}
