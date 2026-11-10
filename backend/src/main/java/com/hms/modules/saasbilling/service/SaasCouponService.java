package com.hms.modules.saasbilling.service;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.saasbilling.dto.request.SaasCouponRequest;
import com.hms.modules.saasbilling.dto.response.SaasCouponResponse;
import com.hms.modules.saasbilling.dto.response.SaasCouponUsageResponse;
import com.hms.modules.saasbilling.entity.SaasCoupon;
import com.hms.modules.saasbilling.mapper.SaasCouponMapper;
import com.hms.modules.saasbilling.repository.SaasCouponRepository;
import com.hms.modules.saasbilling.repository.SaasCouponUsageRepository;
/**
 * SaaS subscription coupon catalogue. Access is restricted to SUPER_ADMIN.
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
        authorizationService.requireAnyRole("SUPER_ADMIN");
        String code = request.code().trim();
        String discountType = request.discountType() == null
                ? null : request.discountType().trim().toUpperCase(Locale.ROOT);
        if (discountType == null || !SUPPORTED_DISCOUNT_TYPES.contains(discountType)) {
            throw new BusinessValidationException("SAAS_COUPON_DISCOUNT_TYPE_UNSUPPORTED",
                    "Unsupported coupon discount type");
        }
        requireUniqueCode(code);
        if (request.validFrom() != null && request.validTo() != null
                && request.validTo().isBefore(request.validFrom())) {
            throw new BusinessValidationException("SAAS_COUPON_INVALID_VALIDITY", "Coupon validity window is invalid");
        }

        Instant now = Instant.now();
        SaasCoupon coupon = new SaasCoupon();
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
    public PageResponse<SaasCouponResponse> list(int page, int size) {
        authorizationService.requireAnyRole("SUPER_ADMIN");
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return PageResponse.from(repository.search(pageRequest), SaasCouponMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public SaasCouponResponse get(UUID id) {
        authorizationService.requireAnyRole("SUPER_ADMIN");
        SaasCoupon coupon = require(id);
        requireCouponAccess(coupon);
        return SaasCouponMapper.toResponse(coupon);
    }

    @Transactional
    public SaasCouponResponse update(UUID id, SaasCouponRequest request) {
        authorizationService.requireAnyRole("SUPER_ADMIN");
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
        authorizationService.requireAnyRole("SUPER_ADMIN");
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
        authorizationService.requireAnyRole("SUPER_ADMIN");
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
        authorizationService.requireAnyRole("SUPER_ADMIN");
    }

    private void requireUniqueCode(String code) {
        boolean exists = repository.findByCode(code).isPresent();
        if (exists) {
            throw new ConflictException("SAAS_COUPON_CODE_EXISTS", "Coupon code already exists");
        }
    }

    private SaasCoupon require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(COUPON_NOT_FOUND_CODE, "SaaS coupon not found"));
    }
}
