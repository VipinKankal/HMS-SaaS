package com.hms.modules.saasbilling.repository;



import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

import com.hms.modules.saasbilling.entity.SaasRefund;
public interface SaasRefundRepository extends JpaRepository<SaasRefund, UUID> {

    @Query("""
            select r from SaasRefund r
            join SaasPayment p on p.id = r.saasPaymentId
            join SaasInvoice i on i.id = p.saasInvoiceId
            where (:organizationId is null or i.organizationId = :organizationId)
              and (:status is null or r.status = :status)
            """)
    Page<SaasRefund> search(@Param("organizationId") UUID organizationId,
                            @Param("status") String status,
                            Pageable pageable);
}
