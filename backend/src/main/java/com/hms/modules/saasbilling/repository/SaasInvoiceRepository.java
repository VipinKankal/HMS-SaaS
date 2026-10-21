package com.hms.modules.saasbilling.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

import com.hms.modules.saasbilling.entity.SaasInvoice;
public interface SaasInvoiceRepository extends JpaRepository<SaasInvoice, UUID> {

    @Query("""
            select i from SaasInvoice i
            where (:companyId is null or i.companyId = :companyId)
              and (:organizationId is null or i.organizationId = :organizationId)
              and (:status is null or i.status = :status)
            """)
    Page<SaasInvoice> search(@Param("companyId") UUID companyId,
                             @Param("organizationId") UUID organizationId,
                             @Param("status") String status,
                             Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from SaasInvoice i where i.id = :id")
    Optional<SaasInvoice> findForUpdate(@Param("id") UUID id);
}
