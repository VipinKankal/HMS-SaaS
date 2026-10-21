package com.hms.modules.user.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

import com.hms.modules.user.entity.UserCredential;
public interface UserCredentialRepository extends JpaRepository<UserCredential, UUID> {

    Optional<UserCredential> findByUserId(UUID userId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select c from UserCredential c where c.userId = :userId")
    Optional<UserCredential> findByUserIdForUpdate(@org.springframework.data.repository.query.Param("userId") UUID userId);
}
