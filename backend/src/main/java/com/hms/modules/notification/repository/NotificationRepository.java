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

    Page<Notification> findByChannelAndStatusOrderByCreatedAtDesc(String channel, String status, Pageable pageable);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            update notifications
            set status = 'PENDING', max_attempts = attempt_count + 1,
                next_attempt_at = :now, updated_at = :now
            where id = :id and channel = 'EMAIL' and status = 'FAILED'
            """, nativeQuery = true)
    int requeueFailedEmail(@Param("id") UUID id, @Param("now") Instant now);

    Page<Notification> findByOrganizationIdAndChannelOrderByCreatedAtDesc(
            UUID organizationId, String channel, Pageable pageable);

    java.util.Optional<Notification> findFirstByOrganizationIdAndChannelAndEventTypeOrderByCreatedAtDesc(
            UUID organizationId, String channel, String eventType);

    boolean existsByOrganizationIdAndBranchIdAndUserIdAndEventTypeAndChannel(
            UUID organizationId, UUID branchId, UUID userId, String eventType, String channel);

    @Query(value = """
            select n.* from notifications n
            where n.user_id = :userId and n.channel = 'IN_APP'
              and n.status in ('PENDING', 'SENDING', 'SENT')
              and (n.scheduled_at is null or n.scheduled_at <= current_timestamp)
              and (:status is null or n.status = :status)
              and (not :unreadOnly or n.read_at is null)
              and not exists (
                select 1 from notification_inbox_state s
                where s.organization_id = n.organization_id and s.user_id = :userId
                  and s.scope_key = 'PLATFORM'
                  and coalesce(n.created_at, '-infinity'::timestamptz) <= s.cleared_before
              )
              and not exists (select 1 from notification_user_clear_state c
                where c.notification_id = n.id and c.user_id = :userId)
            order by n.created_at desc
            """, countQuery = """
            select count(*) from notifications n
            where n.user_id = :userId and n.channel = 'IN_APP'
              and n.status in ('PENDING', 'SENDING', 'SENT')
              and (n.scheduled_at is null or n.scheduled_at <= current_timestamp)
              and (:status is null or n.status = :status)
              and (not :unreadOnly or n.read_at is null)
              and not exists (
                select 1 from notification_inbox_state s
                where s.organization_id = n.organization_id and s.user_id = :userId
                  and s.scope_key = 'PLATFORM'
                  and coalesce(n.created_at, '-infinity'::timestamptz) <= s.cleared_before
              )
              and not exists (select 1 from notification_user_clear_state c
                where c.notification_id = n.id and c.user_id = :userId)
            """, nativeQuery = true)
    Page<Notification> searchPlatformUser(@Param("userId") UUID userId,
                                          @Param("status") String status,
                                          @Param("unreadOnly") boolean unreadOnly,
                                          Pageable pageable);

    @Query(value = """
            select count(*) from notifications n
            where n.user_id = :userId and n.channel = 'IN_APP'
              and n.status in ('PENDING', 'SENDING', 'SENT') and n.read_at is null
              and (n.scheduled_at is null or n.scheduled_at <= current_timestamp)
              and not exists (
                select 1 from notification_inbox_state s
                where s.organization_id = n.organization_id and s.user_id = :userId
                  and s.scope_key = 'PLATFORM'
                  and coalesce(n.created_at, '-infinity'::timestamptz) <= s.cleared_before
              )
              and not exists (select 1 from notification_user_clear_state c
                where c.notification_id = n.id and c.user_id = :userId)
            """, nativeQuery = true)
    long countUnreadForPlatformUser(@Param("userId") UUID userId);

    @Query(value = """
            select exists (select 1 from notifications n
            where n.id = :id and n.user_id = :userId and n.channel = 'IN_APP'
              and n.status in ('PENDING', 'SENDING', 'SENT')
              and (n.scheduled_at is null or n.scheduled_at <= current_timestamp)
              and not exists (select 1 from notification_user_clear_state c
                where c.notification_id = n.id and c.user_id = :userId)
              and not exists (select 1 from notification_inbox_state s
                where s.organization_id = n.organization_id and s.user_id = :userId
                  and s.scope_key = 'PLATFORM'
                  and coalesce(n.created_at, '-infinity'::timestamptz) <= s.cleared_before))
            """, nativeQuery = true)
    boolean isVisibleForPlatformUser(@Param("id") UUID id, @Param("userId") UUID userId);

    @Modifying
    @Query(value = """
            update notifications set read_at = :now, updated_at = :now
            where user_id = :userId and read_at is null and channel = 'IN_APP'
              and status in ('PENDING', 'SENDING', 'SENT')
              and (scheduled_at is null or scheduled_at <= current_timestamp)
              and not exists (select 1 from notification_inbox_state s
                where s.organization_id = notifications.organization_id and s.user_id = :userId
                  and s.scope_key = 'PLATFORM'
                  and coalesce(notifications.created_at, '-infinity'::timestamptz) <= s.cleared_before)
            """, nativeQuery = true)
    int markAllReadForPlatformUser(@Param("userId") UUID userId, @Param("now") Instant now);

    @Query(value = """
            select exists (
                select 1 from notifications n
                where n.id = :id and n.organization_id = :organizationId
                  and n.channel = 'IN_APP' and n.status in ('PENDING', 'SENDING', 'SENT')
                  and (n.scheduled_at is null or n.scheduled_at <= current_timestamp)
                  and (n.user_id = :userId or (n.user_id is null and n.recipient is null))
                  and (:branchId is null or n.branch_id is null or n.branch_id = :branchId)
                  and not exists (
                      select 1 from notification_inbox_state s
                      where s.organization_id = n.organization_id
                        and s.user_id = :userId
                        and (s.scope_key = :scopeKey or (n.branch_id is not null and s.scope_key = n.branch_id::text))
                        and coalesce(n.created_at, '-infinity'::timestamptz) <= s.cleared_before
                  )
                  and not exists (select 1 from notification_user_clear_state c
                    where c.notification_id = n.id and c.user_id = :userId)
            )
            """, nativeQuery = true)
    boolean isVisibleInInbox(@Param("id") UUID id,
                             @Param("organizationId") UUID organizationId,
                             @Param("userId") UUID userId,
                             @Param("branchId") UUID branchId,
                             @Param("scopeKey") String scopeKey);

    @Query(value = """
            select n.* from notifications n
            where n.organization_id = :organizationId
              and n.channel = 'IN_APP' and n.status in ('PENDING', 'SENDING', 'SENT')
              and (n.scheduled_at is null or n.scheduled_at <= current_timestamp)
              and (n.user_id = :userId or (n.user_id is null and n.recipient is null))
              and (:branchId is null or n.branch_id = :branchId or n.branch_id is null)
              and (:status is null or n.status = :status)
              and (not :unreadOnly or
                   (n.user_id = :userId and n.read_at is null) or
                   (n.user_id is null and n.recipient is null and not exists (
                       select 1 from notification_user_read_state r
                       where r.notification_id = n.id and r.organization_id = n.organization_id
                         and r.user_id = :recipientId
                   )))
              and not exists (
                  select 1 from notification_inbox_state s
                  where s.organization_id = n.organization_id
                    and s.user_id = :recipientId
                    and (s.scope_key = :scopeKey or (n.branch_id is not null and s.scope_key = n.branch_id::text))
                    and coalesce(n.created_at, '-infinity'::timestamptz) <= s.cleared_before
              )
              and not exists (select 1 from notification_user_clear_state c
                where c.notification_id = n.id and c.user_id = :recipientId)
            order by n.created_at desc
            """, countQuery = """
            select count(*) from notifications n
            where n.organization_id = :organizationId
              and n.channel = 'IN_APP' and n.status in ('PENDING', 'SENDING', 'SENT')
              and (n.scheduled_at is null or n.scheduled_at <= current_timestamp)
              and (n.user_id = :userId or (n.user_id is null and n.recipient is null))
              and (:branchId is null or n.branch_id = :branchId or n.branch_id is null)
              and (:status is null or n.status = :status)
              and (not :unreadOnly or
                   (n.user_id = :userId and n.read_at is null) or
                   (n.user_id is null and n.recipient is null and not exists (
                       select 1 from notification_user_read_state r
                       where r.notification_id = n.id and r.organization_id = n.organization_id
                         and r.user_id = :recipientId
                   )))
              and not exists (
                  select 1 from notification_inbox_state s
                  where s.organization_id = n.organization_id
                    and s.user_id = :recipientId
                    and (s.scope_key = :scopeKey or (n.branch_id is not null and s.scope_key = n.branch_id::text))
                    and coalesce(n.created_at, '-infinity'::timestamptz) <= s.cleared_before
              )
              and not exists (select 1 from notification_user_clear_state c
                where c.notification_id = n.id and c.user_id = :recipientId)
            """, nativeQuery = true)
    Page<Notification> search(@Param("organizationId") UUID organizationId,
                              @Param("userId") UUID userId,
                              @Param("branchId") UUID branchId,
                              @Param("recipientId") UUID recipientId,
                              @Param("scopeKey") String scopeKey,
                              @Param("status") String status,
                              @Param("unreadOnly") boolean unreadOnly,
                              Pageable pageable);

    @Query(value = """
            select count(*) from notifications n
            where n.organization_id = :organizationId
              and n.channel = 'IN_APP' and n.status in ('PENDING', 'SENDING', 'SENT')
              and (n.scheduled_at is null or n.scheduled_at <= current_timestamp)
              and (n.user_id = :userId or (n.user_id is null and n.recipient is null))
              and ((n.user_id = :userId and n.read_at is null) or
                   (n.user_id is null and n.recipient is null and not exists (
                       select 1 from notification_user_read_state r
                       where r.notification_id = n.id and r.organization_id = n.organization_id
                         and r.user_id = :userId
                   )))
              and (:branchId is null or n.branch_id = :branchId or n.branch_id is null)
              and not exists (
                  select 1 from notification_inbox_state s
                  where s.organization_id = n.organization_id and s.user_id = :userId
                    and (s.scope_key = :scopeKey or (n.branch_id is not null and s.scope_key = n.branch_id::text))
                    and coalesce(n.created_at, '-infinity'::timestamptz) <= s.cleared_before
              )
              and not exists (select 1 from notification_user_clear_state c
                where c.notification_id = n.id and c.user_id = :userId)
            """, nativeQuery = true)
    long countUnreadInInbox(@Param("organizationId") UUID organizationId,
                            @Param("userId") UUID userId,
                            @Param("branchId") UUID branchId,
                            @Param("scopeKey") String scopeKey);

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
    @Query(value = """
            update notifications n
            set read_at = :now, updated_at = :now
            where n.organization_id = :organizationId and n.user_id = :userId and n.read_at is null
              and n.channel = 'IN_APP' and n.status in ('PENDING', 'SENDING', 'SENT')
              and (n.scheduled_at is null or n.scheduled_at <= current_timestamp)
              and (:branchId is null or n.branch_id = :branchId or n.branch_id is null)
              and not exists (
                  select 1 from notification_inbox_state s
                  where s.organization_id = n.organization_id and s.user_id = :userId
                    and (s.scope_key = :scopeKey or (n.branch_id is not null and s.scope_key = n.branch_id::text))
                    and coalesce(n.created_at, '-infinity'::timestamptz) <= s.cleared_before
              )
              and not exists (select 1 from notification_user_clear_state c
                where c.notification_id = n.id and c.user_id = :userId)
            """, nativeQuery = true)
    int markAllRead(@Param("organizationId") UUID organizationId,
                    @Param("userId") UUID userId,
                    @Param("branchId") UUID branchId,
                    @Param("scopeKey") String scopeKey,
                    @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            insert into notification_user_read_state (notification_id, organization_id, user_id, read_at)
            select n.id, n.organization_id, :userId, :now
            from notifications n
            where n.organization_id = :organizationId and n.user_id is null and n.recipient is null
              and n.channel = 'IN_APP' and n.status in ('PENDING', 'SENDING', 'SENT')
              and (n.scheduled_at is null or n.scheduled_at <= current_timestamp)
              and (:branchId is null or n.branch_id = :branchId or n.branch_id is null)
              and not exists (
                  select 1 from notification_inbox_state s
                  where s.organization_id = n.organization_id and s.user_id = :userId
                    and s.scope_key = :scopeKey
                    and coalesce(n.created_at, '-infinity'::timestamptz) <= s.cleared_before
              )
              and not exists (select 1 from notification_user_clear_state c
                where c.notification_id = n.id and c.user_id = :userId)
            on conflict (notification_id, user_id) do nothing
            """, nativeQuery = true)
    int markAllBroadcastRead(@Param("organizationId") UUID organizationId,
                             @Param("userId") UUID userId,
                             @Param("branchId") UUID branchId,
                             @Param("scopeKey") String scopeKey,
                             @Param("now") Instant now);

    @Query(value = """
            select notification_id, read_at from notification_user_read_state
            where organization_id = :organizationId and user_id = :userId
              and notification_id in (:notificationIds)
            """, nativeQuery = true)
    List<Object[]> findRecipientReadStates(@Param("organizationId") UUID organizationId,
                                          @Param("userId") UUID userId,
                                          @Param("notificationIds") List<UUID> notificationIds);

    @Query(value = """
            select read_at from notification_user_read_state
            where organization_id = :organizationId and user_id = :userId and notification_id = :notificationId
            """, nativeQuery = true)
    Instant findRecipientReadAt(@Param("organizationId") UUID organizationId,
                                @Param("userId") UUID userId,
                                @Param("notificationId") UUID notificationId);

    @Modifying
    @Query(value = """
            insert into notification_user_read_state (notification_id, organization_id, user_id, read_at)
            values (:notificationId, :organizationId, :userId, :now)
            on conflict (notification_id, user_id) do nothing
            """, nativeQuery = true)
    int markBroadcastRead(@Param("organizationId") UUID organizationId,
                          @Param("userId") UUID userId,
                          @Param("notificationId") UUID notificationId,
                          @Param("now") Instant now);

    @Modifying
    @Query(value = """
            insert into notification_user_clear_state (notification_id, organization_id, user_id, cleared_at)
            select n.id, n.organization_id, :userId, clock_timestamp()
            from notifications n where n.id = :notificationId
            on conflict (notification_id, user_id) do nothing
            """, nativeQuery = true)
    int clearForRecipient(@Param("notificationId") UUID notificationId, @Param("userId") UUID userId);
}
