package com.hms.saasbilling;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SaasTaxRecordRepository extends JpaRepository<SaasTaxRecord, UUID> {

    List<SaasTaxRecord> findBySaasInvoiceId(UUID saasInvoiceId);
}