package com.hms.saasbilling.service;

import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import com.hms.audit.service.AuditService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.common.security.AuthorizationService;
import com.hms.saasbilling.dto.request.SaasCouponRequest;
import com.hms.saasbilling.dto.response.SaasCouponResponse;
import com.hms.saasbilling.dto.response.SaasCouponUsageResponse;
import com.hms.saasbilling.entity.SaasCoupon;
import com.hms.saasbilling.mapper.SaasCouponMapper;
import com.hms.saasbilling.repository.SaasCouponRepository;
import com.hms.saasbilling.repository.SaasCouponUsageRepository;
/**
 * SaaS (company subscription) coupon catalogue. Access is restricted to SUPER_ADMIN and
 * COMPANY_ADMIN; company admins may only manage their own company's coupons.
 */
@Service
public class SaasCouponService {

    private static final String COUPON_NOT_FOUND_CODE = "SAAS_COUPON_NOT_FOUND";
    private static final String AUDIT_MODULE = "SAAS_BILLING";
    private static final String AUDIT_ENTITY_TYPE = "SaasCoupon";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final Set<String> SUPPORTED_DISCOUNT_TYPES = Set.of("PERCENTAGE", "FIXED");
    private static final Set<String> SUPPORTED_STATUSES = Set.of("ACTIVE", "INACTIVE");

    private final SaasCouponRepository repository;
    private final SaasCouponUsageRepository usageRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public SaasCouponService(SaasCouponRepository repository,
                             SaasCouponUsageRepository usageRepository,
                             AuthorizationService authorizationService,
                             AuditService auditService) {
        this.repository = repository;
        this.usageRepository = usageRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional
    public SaasCouponResponse create(SaasCouponRequest request) {
        authorizationService.requireAnyRole("SUPER_ADMIN", "COMPANY_ADMIN");
        UUID companyId = resolveCompanyScope(request.companyId());
        String code = request.code().trim();
        String discountType = request.discountType() == null
                ? null : request.discountType().trim().toUpperCase(Locale.ROOT);
        if (discountType == null || !SUPPORTED_DISCOUNT_TYPES.contains(discountType)) {
            throw new BusinessValidationException("SAAS_COUPON_DISCOUNT_TYPE_UNSUPPORTED",
                    "Unsupported coupon discount type");
        }
        requireUniqueCode(companyId, code);
        if (request.validFrom() != null && request.validTo() != null
                && request.validTo().isBefore(request.validFrom())) {
            throw new BusinessValidationException("SAAS_COUPON_INVALID_VALIDITY", "Coupon validity window is invalid");
        }

        Instant now = Instant.now();
        SaasCoupon coupon = new SaasCoupon();
        coupon.setCompanyId(companyId);
        coupon.setCode(code);
        coupon.setName(request.name());
        coupon.setDiscountType(discountType);
        coupon.setDiscountValue(request.discountValue());
        coupon.setMaxDiscountAmount(request.maxDiscountAmount());
        coupon.setMaxTotalUsages(request.maxTotalUsages());
        coupon.setMaxUsagesPerOrganization(request.maxUsagesPerOrganization());
        coupon.setValidFrom(request.validFrom());
        coupon.setValidTo(request.validTo());
        coupon.setStatus(request.status() == null || request.status().isBlank()
                ? STATUS_ACTIVE : request.status().trim().toUpperCase(Locale.ROOT));
        coupon.setCreatedAt(now);
        coupon.setUpdatedAt(now);
        SaasCoupon saved = repository.save(coupon);

        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SAAS_COUPON_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return SaasCouponMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<SaasCouponResponse> list(UUID companyId, int page, int size) {
        UUID filterCompany = resolveListCompanyFilter(companyId);
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, PropertyPaths.path(SaasCoupon::getCreatedAt)));
        return PageResponse.from(repository.search(filterCompany, pageRequest), SaasCouponMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public SaasCouponResponse get(UUID id) {
        authorizationService.requireAnyRole("SUPER_ADMIN", "COMPANY_ADMIN");
        SaasCoupon coupon = require(id);
        requireCouponAccess(coupon);
        return SaasCouponMapper.toResponse(coupon);
    }

    @Transactional
    public SaasCouponResponse update(UUID id, SaasCouponRequest request) {
        authorizationService.requireAnyRole("SUPER_ADMIN", "COMPANY_ADMIN");
        SaasCoupon coupon = require(id);
        requireCouponAccess(coupon);
        String discountType = request.discountType() == null
                ? null : request.discountType().trim().toUpperCase(Locale.ROOT);
        if (discountType == null || !SUPPORTED_DISCOUNT_TYPES.contains(discountType)) {
            throw new BusinessValidationException("SAAS_COUPON_DISCOUNT_TYPE_UNSUPPORTED",
                    "Unsupported coupon discount type");
        }
        if (request.validFrom() != null && request.validTo() != null
                && request.validTo().isBefore(request.validFrom())) {
            throw new BusinessValidationException("SAAS_COUPON_INVALID_VALIDITY", "Coupon validity window is invalid");
        }
        coupon.setName(request.name());
        coupon.setDiscountType(discountType);
        coupon.setDiscountValue(request.discountValue());
        coupon.setMaxDiscountAmount(request.maxDiscountAmount());
        coupon.setMaxTotalUsages(request.maxTotalUsages());
        coupon.setMaxUsagesPerOrganization(request.maxUsagesPerOrganization());
        coupon.setValidFrom(request.validFrom());
        coupon.setValidTo(request.validTo());
        if (request.status() != null && !request.status().isBlank()) {
            coupon.setStatus(normalizeStatus(request.status()));
        }
        coupon.setUpdatedAt(Instant.now());
        SaasCoupon saved = repository.save(coupon);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SAAS_COUPON_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return SaasCouponMapper.toResponse(saved);
    }

    @Transactional
    public SaasCouponResponse setStatus(UUID id, String status) {
        authorizationService.requireAnyRole("SUPER_ADMIN", "COMPANY_ADMIN");
        SaasCoupon coupon = require(id);
        requireCouponAccess(coupon);
        coupon.setStatus(normalizeStatus(status));
        coupon.setUpdatedAt(Instant.now());
        SaasCoupon saved = repository.save(coupon);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SAAS_COUPON_STATUS_CHANGE", AUDIT_ENTITY_TYPE, saved.getId()));
        return SaasCouponMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public java.util.List<SaasCouponUsageResponse> listUsages(UUID id) {
        authorizationService.requireAnyRole("SUPER_ADMIN", "COMPANY_ADMIN");
        SaasCoupon coupon = require(id);
        requireCouponAccess(coupon);
        return usageRepository.findByCouponIdOrderByUsedAtDesc(id).stream()
                .map(SaasCouponMapper::toResponse)
                .toList();
    }

    private String normalizeStatus(String status) {
        String normalized = status == null ? null : status.trim().toUpperCase(Locale.ROOT);
        if (normalized == null || !SUPPORTED_STATUSES.contains(normalized)) {
            throw new BusinessValidationException("SAAS_COUPON_STATUS_INVALID", "Unsupported coupon status");
        }
        return normalized;
    }

    private void requireCouponAccess(SaasCoupon coupon) {
        var user = authorizationService.currentUser();
        if (user.hasRole("SUPER_ADMIN") || coupon.getCompanyId() == null) {
            return;
        }
        if (user.companyId() == null || !coupon.getCompanyId().equals(user.companyId())) {
            throw new ResourceNotFoundException(COUPON_NOT_FOUND_CODE, "SaaS coupon not found");
        }
    }

    private UUID resolveCompanyScope(UUID requestedCompanyId) {
        var user = authorizationService.currentUser();
        if (user.hasRole("SUPER_ADMIN")) {
            return requestedCompanyId;
        }
        UUID companyId = user.companyId();
        if (companyId == null) {
            throw new AuthorizationException("COMPANY_CONTEXT_REQUIRED", "No company context is available");
        }
        if (requestedCompanyId != null && !requestedCompanyId.equals(companyId)) {
            throw new AuthorizationException("COMPANY_ACCESS_DENIED", "Resource belongs to a different company");
        }
        return companyId;
    }

    private UUID resolveListCompanyFilter(UUID requestedCompanyId) {
        authorizationService.requireAnyRole("SUPER_ADMIN", "COMPANY_ADMIN");
        var user = authorizationService.currentUser();
        if (user.hasRole("SUPER_ADMIN")) {
            return requestedCompanyId;
        }
        if (user.companyId() == null) {
            throw new AuthorizationException("COMPANY_CONTEXT_REQUIRED", "No company context is available");
        }
        return user.companyId();
    }

    private void requireUniqueCode(UUID companyId, String code) {
        boolean exists = companyId == null
                ? repository.findByCompanyIdIsNullAndCode(code).isPresent()
                : repository.findByCompanyIdAndCode(companyId, code).isPresent();
        if (exists) {
            throw new ConflictException("SAAS_COUPON_CODE_EXISTS", "Coupon code already exists");
        }
    }

    private SaasCoupon require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(COUPON_NOT_FOUND_CODE, "SaaS coupon not found"));
    }
}
