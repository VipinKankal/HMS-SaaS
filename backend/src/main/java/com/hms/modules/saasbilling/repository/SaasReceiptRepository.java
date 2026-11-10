package com.hms.modules.saasbilling.repository;



import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.saasbilling.entity.SaasReceipt;
public interface SaasReceiptRepository extends JpaRepository<SaasReceipt, UUID> {

    Optional<SaasReceipt> findBySaasPaymentId(UUID saasPaymentId);

    List<SaasReceipt> findBySaasPaymentIdIn(List<UUID> saasPaymentIds);

    @Query("""
            select r from SaasReceipt r
            join SaasPayment p on p.id = r.saasPaymentId
            join SaasInvoice i on i.id = p.saasInvoiceId
            where (:organizationId is null or i.organizationId = :organizationId)
            """)
    Page<SaasReceipt> search(@Param("organizationId") UUID organizationId, Pageable pageable);
}
