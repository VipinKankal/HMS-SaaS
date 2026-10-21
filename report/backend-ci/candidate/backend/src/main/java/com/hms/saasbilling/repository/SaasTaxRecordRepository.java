package com.hms.saasbilling.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

import com.hms.saasbilling.entity.SaasTaxRecord;
public interface SaasTaxRecordRepository extends JpaRepository<SaasTaxRecord, UUID> {

    List<SaasTaxRecord> findBySaasInvoiceId(UUID saasInvoiceId);
}