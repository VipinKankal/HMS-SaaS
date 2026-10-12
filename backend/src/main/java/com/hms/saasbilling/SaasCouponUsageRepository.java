package com.hms.saasbilling;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SaasCouponUsageRepository extends JpaRepository<SaasCouponUsage, UUID> {

    long countByCouponId(UUID couponId);

    long countByCouponIdAndOrganizationId(UUID couponId, UUID organizationId);
}
