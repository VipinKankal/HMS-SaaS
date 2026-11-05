package com.hms.modules.user.repository;

import com.hms.modules.user.entity.AuthMfaChallenge;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface AuthMfaChallengeRepository extends JpaRepository<AuthMfaChallenge, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from AuthMfaChallenge c where c.challengeHash = :hash")
    Optional<AuthMfaChallenge> findByChallengeHashForUpdate(@Param("hash") String hash);

    @Modifying
    @Query("update AuthMfaChallenge c set c.invalidatedAt = :now where c.userId = :userId and c.consumedAt is null and c.invalidatedAt is null")
    int invalidateActiveForUser(@Param("userId") UUID userId, @Param("now") java.time.Instant now);
}
