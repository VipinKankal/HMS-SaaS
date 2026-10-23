package com.hms.modules.saasbilling.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.saasbilling.entity.SaasPaymentTransaction;
public interface SaasPaymentTransactionRepository extends JpaRepository<SaasPaymentTransaction, UUID> {

    Optional<SaasPaymentTransaction> findFirstBySaasPaymentIdOrderByCreatedAtDesc(UUID saasPaymentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from SaasPaymentTransaction t where t.transactionReference = :reference")
    Optional<SaasPaymentTransaction> findByReferenceForUpdate(@Param("reference") String reference);
}
