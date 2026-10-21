package com.hms.modules.saasbilling.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

import com.hms.modules.saasbilling.entity.SaasInvoiceItem;
public interface SaasInvoiceItemRepository extends JpaRepository<SaasInvoiceItem, UUID> {

    List<SaasInvoiceItem> findBySaasInvoiceId(UUID saasInvoiceId);
}