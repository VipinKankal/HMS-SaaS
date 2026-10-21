package com.hms.modules.saasbilling.mapper;

import com.hms.modules.saasbilling.dto.response.SaasCouponResponse;
import com.hms.modules.saasbilling.dto.response.SaasCouponUsageResponse;
import com.hms.modules.saasbilling.entity.SaasCoupon;
import com.hms.modules.saasbilling.entity.SaasCouponUsage;
public final class SaasCouponMapper {

    private SaasCouponMapper() { }

    public static SaasCouponResponse toResponse(SaasCoupon entity) {
        return new SaasCouponResponse(
                entity.getId(),
                entity.getCompanyId(),
                entity.getCode(),
                entity.getName(),
                entity.getDiscountType(),
                entity.getDiscountValue(),
                entity.getMaxDiscountAmount(),
                entity.getMaxTotalUsages(),
                entity.getMaxUsagesPerOrganization(),
                entity.getValidFrom(),
                entity.getValidTo(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static SaasCouponUsageResponse toResponse(SaasCouponUsage entity) {
        return new SaasCouponUsageResponse(
                entity.getId(),
                entity.getCouponId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getSaasInvoiceId(),
                entity.getDiscountAmount(),
                entity.getUsedAt(),
                entity.getCreatedAt());
    }
}
