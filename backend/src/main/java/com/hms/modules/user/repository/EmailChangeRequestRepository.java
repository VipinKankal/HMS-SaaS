package com.hms.modules.user.repository;

import com.hms.modules.user.entity.EmailChangeRequest;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmailChangeRequestRepository extends JpaRepository<EmailChangeRequest, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from EmailChangeRequest r where r.userId = :userId and r.status in :statuses")
    List<EmailChangeRequest> findActiveForUpdate(@Param("userId") UUID userId,
                                                  @Param("statuses") List<String> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from EmailChangeRequest r where r.verificationTokenHash = :tokenHash")
    Optional<EmailChangeRequest> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    Optional<EmailChangeRequest> findFirstByUserIdAndStatusInOrderByCreatedAtDesc(
            UUID userId, List<String> statuses);

    Optional<EmailChangeRequest> findByVerificationTokenHash(String tokenHash);
}
