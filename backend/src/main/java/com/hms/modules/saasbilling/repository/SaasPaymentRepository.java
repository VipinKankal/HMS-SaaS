package com.hms.modules.saasbilling.repository;


import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.saasbilling.entity.SaasPayment;
public interface SaasPaymentRepository extends JpaRepository<SaasPayment, UUID> {

    List<SaasPayment> findBySaasInvoiceId(UUID saasInvoiceId);

    @Query("""
            select p from SaasPayment p
            join SaasInvoice i on i.id = p.saasInvoiceId
            where (:companyId is null or i.companyId = :companyId)
              and (:organizationId is null or p.organizationId = :organizationId)
              and (:status is null or p.status = :status)
            """)
    Page<SaasPayment> search(@Param("companyId") UUID companyId,
                             @Param("organizationId") UUID organizationId,
                             @Param("status") String status,
                             Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from SaasPayment p where p.id = :id")
    Optional<SaasPayment> findForUpdate(@Param("id") UUID id);

    Optional<SaasPayment> findByReferenceNumber(String referenceNumber);
}
