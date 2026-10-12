package com.hms.saasbilling;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SaasInvoiceItemRepository extends JpaRepository<SaasInvoiceItem, UUID> {

    List<SaasInvoiceItem> findBySaasInvoiceId(UUID saasInvoiceId);
}