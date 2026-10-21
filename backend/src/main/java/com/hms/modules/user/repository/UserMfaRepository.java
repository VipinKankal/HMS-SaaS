package com.hms.modules.user.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

import com.hms.modules.user.entity.UserMfa;
public interface UserMfaRepository extends JpaRepository<UserMfa, UUID> {

    Optional<UserMfa> findByUserId(UUID userId);

    boolean existsByUserIdAndEnabledTrue(UUID userId);

    @Query("UPDATE UserMfa m SET m.lastVerifiedCounter = :counter WHERE m.userId = :userId AND (m.lastVerifiedCounter IS NULL OR m.lastVerifiedCounter < :counter)")
    int updateLastVerifiedCounterAtomic(@Param("userId") UUID userId, @Param("counter") Long counter);

    @Query("SELECT m.lastVerifiedCounter FROM UserMfa m WHERE m.userId = :userId")
    Long findLastVerifiedCounterByUserId(@Param("userId") UUID userId);
}