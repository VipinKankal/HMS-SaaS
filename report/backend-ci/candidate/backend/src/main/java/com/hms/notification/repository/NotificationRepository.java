package com.hms.modules.notification.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hms.modules.notification.entity.Notification;
public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    @Query("""
            select n from Notification n
            where n.organizationId = :organizationId
              and (:userId is null or n.userId = :userId)
              and (:status is null or n.status = :status)
            """)
    Page<Notification> search(@Param("organizationId") UUID organizationId,
                              @Param("userId") UUID userId,
                              @Param("status") String status,
                              Pageable pageable);

    /**
     * Durable queue poll: PENDING notifications whose schedule (if any) and retry backoff are due.
     */
    @Query("""
            select n from Notification n
            where n.status = 'PENDING'
              and (n.scheduledAt is null or n.scheduledAt <= :now)
              and (n.nextAttemptAt is null or n.nextAttemptAt <= :now)
            order by n.createdAt asc
            """)
    List<Notification> findDue(@Param("now") Instant now, Pageable pageable);

    /**
     * Atomically claims a notification for delivery by moving it PENDING -> SENDING and counting the
     * attempt. Only one dispatcher can win the claim, so a message is never sent twice concurrently.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Notification n
            set n.status = 'SENDING',
                n.attemptCount = (n.attemptCount + 1),
                n.updatedAt = :now
            where n.id = :id and n.status = 'PENDING'
              and (n.scheduledAt is null or n.scheduledAt <= :now)
              and (n.nextAttemptAt is null or n.nextAttemptAt <= :now)
              and n.attemptCount < n.maxAttempts
            """)
    int claimForDelivery(@Param("id") UUID id, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Notification n
            set n.readAt = :now, n.updatedAt = :now
            where n.organizationId = :organizationId and n.readAt is null
            """)
    int markAllRead(@Param("organizationId") UUID organizationId, @Param("now") Instant now);
}
