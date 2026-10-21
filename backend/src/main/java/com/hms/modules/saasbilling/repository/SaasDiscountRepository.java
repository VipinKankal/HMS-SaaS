package com.hms.modules.saasbilling.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

import com.hms.modules.saasbilling.entity.SaasDiscount;
public interface SaasDiscountRepository extends JpaRepository<SaasDiscount, UUID> {

    List<SaasDiscount> findBySaasInvoiceId(UUID saasInvoiceId);
}