package com.hms.saasbilling.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

import com.hms.saasbilling.entity.SaasDiscount;
public interface SaasDiscountRepository extends JpaRepository<SaasDiscount, UUID> {

    List<SaasDiscount> findBySaasInvoiceId(UUID saasInvoiceId);
}