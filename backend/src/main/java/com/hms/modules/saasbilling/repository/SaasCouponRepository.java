package com.hms.modules.saasbilling.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

import com.hms.modules.saasbilling.entity.SaasCoupon;
public interface SaasCouponRepository extends JpaRepository<SaasCoupon, UUID> {

    Optional<SaasCoupon> findByCode(String code);

    @Query("select c from SaasCoupon c")
    Page<SaasCoupon> search(Pageable pageable);
}
