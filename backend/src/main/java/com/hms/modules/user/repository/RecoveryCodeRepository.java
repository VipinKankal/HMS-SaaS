package com.hms.modules.user.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.user.entity.RecoveryCode;
public interface RecoveryCodeRepository extends JpaRepository<RecoveryCode, UUID> {

    List<RecoveryCode> findByUserMfaId(UUID userMfaId);

    @Query("SELECT rc FROM RecoveryCode rc WHERE rc.userMfaId = :userMfaId AND rc.usedAt IS NULL")
    List<RecoveryCode> findUnusedByUserMfaId(@Param("userMfaId") UUID userMfaId);

    Optional<RecoveryCode> findByIdAndUserMfaId(UUID id, UUID userMfaId);

    void deleteByUserMfaId(UUID userMfaId);
}