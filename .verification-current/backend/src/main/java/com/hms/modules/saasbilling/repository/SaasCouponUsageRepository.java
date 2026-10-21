package com.hms.modules.saasbilling.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

import com.hms.modules.saasbilling.entity.SaasCouponUsage;
public interface SaasCouponUsageRepository extends JpaRepository<SaasCouponUsage, UUID> {

    long countByCouponId(UUID couponId);

    long countByCouponIdAndOrganizationId(UUID couponId, UUID organizationId);

    List<SaasCouponUsage> findByCouponIdOrderByUsedAtDesc(UUID couponId);
}
