package com.hms.modules.saasbilling.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

import com.hms.modules.saasbilling.entity.SaasCoupon;
public interface SaasCouponRepository extends JpaRepository<SaasCoupon, UUID> {

    Optional<SaasCoupon> findByCompanyIdAndCode(UUID companyId, String code);

    Optional<SaasCoupon> findByCompanyIdIsNullAndCode(String code);

    @Query("""
            select c from SaasCoupon c
            where (:companyId is null or c.companyId = :companyId or c.companyId is null)
            """)
    Page<SaasCoupon> search(@Param("companyId") UUID companyId, Pageable pageable);
}
