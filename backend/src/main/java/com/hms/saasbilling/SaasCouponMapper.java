package com.hms.saasbilling;

final class SaasCouponMapper {

    private SaasCouponMapper() { }

    static SaasCouponResponse toResponse(SaasCoupon entity) {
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
}
