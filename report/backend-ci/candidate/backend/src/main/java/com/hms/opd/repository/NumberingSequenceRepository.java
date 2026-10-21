package com.hms.modules.opd.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.opd.entity.NumberingSequence;
public interface NumberingSequenceRepository extends JpaRepository<NumberingSequence, UUID> {

    // Locks the namespace even when its sequence row does not exist yet.
    @Query(value = "select count(*) from pg_advisory_xact_lock(hashtextextended(:scope, 0))", nativeQuery = true)
    long lockScope(@Param("scope") String scope);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select n from NumberingSequence n
            where n.sequenceType = :sequenceType
              and ((:organizationId is null and n.organizationId is null) or n.organizationId = :organizationId)
              and ((:branchId is null and n.branchId is null) or n.branchId = :branchId)
            """)
    Optional<NumberingSequence> findForUpdate(@Param("sequenceType") String sequenceType,
                                              @Param("organizationId") UUID organizationId,
                                              @Param("branchId") UUID branchId);
}
