package com.hms.saasbilling.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

import com.hms.saasbilling.entity.SaasInvoiceItem;
public interface SaasInvoiceItemRepository extends JpaRepository<SaasInvoiceItem, UUID> {

    List<SaasInvoiceItem> findBySaasInvoiceId(UUID saasInvoiceId);
}