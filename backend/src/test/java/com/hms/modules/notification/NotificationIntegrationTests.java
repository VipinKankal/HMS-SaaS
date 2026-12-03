package com.hms.modules.notification;


import com.hms.modules.notification.service.NotificationDeliveryService;
import com.hms.modules.notification.service.NotificationDeliveryStore;
import com.hms.modules.notification.service.NotificationDeliveryService.DeliveryOutcome;

import com.hms.testing.PostgresTestDatabase;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hms.security.AuthenticatedUser;
import com.hms.security.HmsAuthenticationToken;
import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.event.NotificationEventPublisher;
import com.hms.modules.notification.repository.NotificationRepository;
import com.hms.modules.notification.service.NotificationService;
@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=none", "logging.level.root=WARN"})
@EnabledIf("databaseAvailable")
class NotificationIntegrationTests {

    static boolean databaseAvailable() { return PostgresTestDatabase.available(); }

    @DynamicPropertySource static void database(DynamicPropertyRegistry properties) { PostgresTestDatabase.configure(properties); }

    @Autowired NotificationService service;
    @Autowired NotificationDeliveryService deliveryService;
    @Autowired NotificationDeliveryStore deliveryStore;
    @Autowired NotificationEventPublisher publisher;
    @Autowired NotificationRepository repository;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactions;
    @Autowired jakarta.persistence.EntityManager entityManager;
    @Autowired org.springframework.context.ApplicationContext context;

    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    @Test
    void testContextDisablesExternalProvidersAndBackgroundDelivery() {
        assertThat(context.getBeansOfType(com.hms.modules.notification.provider.SmtpNotificationProvider.class)).isEmpty();
        assertThat(context.getBeansOfType(com.hms.modules.notification.provider.HttpNotificationProvider.class)).isEmpty();
        assertThat(context.getBeansOfType(com.hms.modules.notification.service.NotificationDispatchJob.class)).isEmpty();
        assertThat(context.getEnvironment().getProperty("hms.notification.immediate-dispatch.enabled", Boolean.class))
                .isFalse();
    }

    @Test
    void committedBusinessTransactionEnqueuesDurableNotificationAndRollbackDropsIt() {
        UUID org = UUID.randomUUID();
        authenticate(org);
        String committed = "EVT_" + UUID.randomUUID();

        new TransactionTemplate(transactions).executeWithoutResult(status ->
                publisher.publish(event(org, committed, "IN_APP", null)));

        assertThat(count(org, committed)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT status FROM notifications WHERE organization_id = ? AND event_type = ?",
                String.class, org, committed)).isEqualTo("PENDING");

        String rolledBack = "EVT_" + UUID.randomUUID();
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            publisher.publish(event(org, rolledBack, "IN_APP", null));
            status.setRollbackOnly();
        });

        assertThat(count(org, rolledBack)).isZero();
    }

    @Test
    void queueInsertParticipatesInBusinessTransactionAndRollsBackAtomically() {
        UUID org = UUID.randomUUID();
        String type = "EVT_" + UUID.randomUUID();
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            service.enqueue(event(org, type, "IN_APP", null));
            entityManager.flush();
            assertThat(count(org, type)).isEqualTo(1);
            status.setRollbackOnly();
        });
        assertThat(count(org, type)).isZero();
    }

    @Test
    void dispatchSendsThroughProviderAndRecordsSuccessLog() {
        UUID org = UUID.randomUUID();
        UUID id = service.enqueue(event(org, "EVT_" + UUID.randomUUID(), "IN_APP", null));

        DeliveryOutcome outcome = deliveryService.dispatch(id);

        assertThat(outcome).isEqualTo(DeliveryOutcome.SENT);
        assertThat(jdbc.queryForObject("SELECT status FROM notifications WHERE id = ?", String.class, id))
                .isEqualTo("SENT");
        assertThat(jdbc.queryForObject("SELECT attempt_count FROM notifications WHERE id = ?", Integer.class, id))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT sent_at FROM notifications WHERE id = ?", Instant.class, id))
                .isNotNull();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notification_logs WHERE notification_id = ? AND status = 'SUCCESS'", Integer.class, id)).isEqualTo(1);
    }

    @Test
    void failingChannelRetriesWithBackoffThenMarksFailed() {
        UUID org = UUID.randomUUID();
        UUID id = service.enqueue(event(org, "EVT_" + UUID.randomUUID(), "EMAIL", null));

        assertThat(deliveryService.dispatch(id)).isEqualTo(DeliveryOutcome.FAILED);
        assertThat(jdbc.queryForObject("SELECT status FROM notifications WHERE id = ?", String.class, id))
                .isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("SELECT attempt_count FROM notifications WHERE id = ?", Integer.class, id))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT next_attempt_at FROM notifications WHERE id = ?", Instant.class, id))
                .isNotNull();

        assertThat(deliveryService.dispatch(id)).isEqualTo(DeliveryOutcome.SKIPPED);
        jdbc.update("update notifications set next_attempt_at=now()-interval '1 second' where id=?", id);
        deliveryService.dispatch(id);
        jdbc.update("update notifications set next_attempt_at=now()-interval '1 second' where id=?", id);
        deliveryService.dispatch(id);

        assertThat(jdbc.queryForObject("SELECT status FROM notifications WHERE id = ?", String.class, id))
                .isEqualTo("FAILED");
        assertThat(jdbc.queryForObject("SELECT attempt_count FROM notifications WHERE id = ?", Integer.class, id))
                .isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notification_logs WHERE notification_id = ? AND status = 'FAILED'", Integer.class, id)).isEqualTo(3);
    }

    @Test
    void failedEmailCanBeRequeuedOnceWithoutCreatingAnotherNotification() {
        UUID org = UUID.randomUUID();
        UUID id = service.enqueue(event(org, "EVT_" + UUID.randomUUID(), "EMAIL", "recipient@example.test"));
        jdbc.update("update notifications set status='FAILED', attempt_count=3, max_attempts=3 where id=?", id);

        assertThat(deliveryStore.requeueFailedEmail(id)).isTrue();
        assertThat(deliveryStore.requeueFailedEmail(id)).isFalse();
        assertThat(jdbc.queryForMap("select status, attempt_count, max_attempts from notifications where id=?", id))
                .containsEntry("status", "PENDING")
                .containsEntry("attempt_count", 3)
                .containsEntry("max_attempts", 4);
        Instant dueCheckTime = Instant.now().plusSeconds(1);
        assertThat(jdbc.queryForObject("""
                select count(*) from notifications
                where id = ? and status = 'PENDING'
                  and (scheduled_at is null or scheduled_at <= ?)
                  and (next_attempt_at is null or next_attempt_at <= ?)
                """, Integer.class, id, java.sql.Timestamp.from(dueCheckTime),
                java.sql.Timestamp.from(dueCheckTime))).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from notifications where id=?", Integer.class, id)).isEqualTo(1);
    }

    @Test
    void sendIsIdempotentForAnAlreadyClaimedNotification() {
        UUID org = UUID.randomUUID();
        UUID id = service.enqueue(event(org, "EVT_" + UUID.randomUUID(), "IN_APP", null));
        assertThat(deliveryService.dispatch(id)).isEqualTo(DeliveryOutcome.SENT);
        assertThat(deliveryService.dispatch(id)).isEqualTo(DeliveryOutcome.SKIPPED);
    }

    @Test
    void listAndGetAreScopedToAuthenticatedOrganization() {
        UUID org = UUID.randomUUID();
        authenticate(org);
        UUID id = service.enqueue(event(org, "EVT_" + UUID.randomUUID(), "IN_APP", null));

        assertThat(service.list(null, null, 0, 100).content())
                .extracting(value -> value.id()).contains(id);

        UUID other = UUID.randomUUID();
        authenticate(other);
        assertThat(service.list(null, null, 0, 100).content())
                .extracting(value -> value.id()).doesNotContain(id);
        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
    }

    @Test
    void clearAllPersistsPerUserAndBranchAndKeepsNotificationsCreatedLater() {
        UUID org = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        UUID branch = UUID.randomUUID();
        createOrganization(org);
        authenticate(org, user, branch);

        UUID oldNotification = service.enqueue(event(org, branch, "OLD_" + UUID.randomUUID()));
        jdbc.update("update notifications set created_at = clock_timestamp() - interval '1 minute' where id = ?", oldNotification);
        service.clearAll();

        assertThat(service.list(null, null, 0, 100).content())
                .extracting(value -> value.id()).doesNotContain(oldNotification);
        assertThatThrownBy(() -> service.get(oldNotification))
                .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);

        UUID newNotification = service.enqueue(event(org, branch, "NEW_" + UUID.randomUUID()));
        assertThat(service.list(null, null, 0, 100).content())
                .extracting(value -> value.id()).contains(newNotification).doesNotContain(oldNotification);

        // A second browser session for this identity sees the same cleared state.
        authenticate(org, user, branch);
        assertThat(service.list(null, null, 0, 100).content())
                .extracting(value -> value.id()).contains(newNotification).doesNotContain(oldNotification);

        // Another account in the same tenant has an independent inbox cursor.
        authenticate(org, UUID.randomUUID(), branch);
        assertThat(service.list(null, null, 0, 100).content())
                .extracting(value -> value.id()).contains(oldNotification);

        // Branch state does not leak to another branch; branch-bound rows stay isolated.
        UUID otherBranch = UUID.randomUUID();
        UUID otherBranchNotification = service.enqueue(event(org, otherBranch, "OTHER_" + UUID.randomUUID()));
        authenticate(org, user, otherBranch);
        assertThat(service.list(null, null, 0, 100).content())
                .extracting(value -> value.id()).contains(otherBranchNotification).doesNotContain(oldNotification);
    }

    @Test
    void platformSuperAdminClearAllPersistsRecipientCursorAndKeepsLaterNotifications() {
        UUID org = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        createOrganization(org);
        authenticatePlatform(user);
        UUID oldNotification = service.enqueue(new NotificationEvent(org, null, user, null,
                "PLATFORM_OLD_" + UUID.randomUUID(), "IN_APP", null, null, Map.of(),
                "Title", "Body", null));

        service.clearAll();

        assertThat(service.list(null, null, 0, 100).content())
                .extracting(value -> value.id()).doesNotContain(oldNotification);
        assertThat(jdbc.queryForObject("select count(*) from notification_inbox_state where organization_id=? and user_id=? and scope_key='PLATFORM'",
                Integer.class, org, user)).isEqualTo(1);

        UUID newNotification = service.enqueue(new NotificationEvent(org, null, user, null,
                "PLATFORM_NEW_" + UUID.randomUUID(), "IN_APP", null, null, Map.of(),
                "Title", "Body", null));
        assertThat(service.list(null, null, 0, 100).content())
                .extracting(value -> value.id()).contains(newNotification).doesNotContain(oldNotification);
    }

    @Test
    void unreadCountTracksReadAndClearStateForAuthenticatedInbox() {
        UUID org = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        createOrganization(org);
        authenticate(org, user, null);
        UUID first = service.enqueue(event(org, "COUNT_A_" + UUID.randomUUID(), "IN_APP", null));
        UUID second = service.enqueue(event(org, "COUNT_B_" + UUID.randomUUID(), "IN_APP", null));

        assertThat(service.unreadCount()).isEqualTo(2);
        service.markRead(first);
        assertThat(service.unreadCount()).isEqualTo(1);
        service.clearAll();
        assertThat(service.unreadCount()).isZero();
        assertThat(service.markAllRead()).isZero();
        assertThat(jdbc.queryForObject("select read_at is null from notifications where id = ?", Boolean.class, second))
                .isTrue();

        UUID afterClear = service.enqueue(event(org, "COUNT_C_" + UUID.randomUUID(), "IN_APP", null));
        assertThat(service.unreadCount()).isEqualTo(1);
        assertThat(service.list(null, null, true, 0, 20).content())
                .extracting(value -> value.id()).containsExactly(afterClear);
    }

    @Test
    void addressTargetedDeliveryIsNotBroadcastToAuthenticatedInbox() {
        UUID org = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        createOrganization(org);
        authenticate(org, user, null);
        UUID privateDelivery = service.enqueue(event(org, "EMAIL_TARGET_" + UUID.randomUUID(), "EMAIL", "someone@example.test"));
        UUID broadcast = service.enqueue(event(org, "IN_APP_BROADCAST_" + UUID.randomUUID(), "IN_APP", null));

        assertThat(service.list(null, null, 0, 20).content())
                .extracting(value -> value.id()).contains(broadcast).doesNotContain(privateDelivery);
        assertThat(service.unreadCount()).isEqualTo(1);
        assertThatThrownBy(() -> service.get(privateDelivery))
                .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
    }

    @Test
    void broadcastReadStateIsPrivateToEachAuthenticatedRecipient() {
        UUID org = UUID.randomUUID();
        UUID firstUser = UUID.randomUUID();
        UUID branch = UUID.randomUUID();
        createOrganization(org);
        authenticate(org, firstUser, branch);
        UUID broadcast = service.enqueue(event(org, branch, "BROADCAST_READ_" + UUID.randomUUID()));

        service.markRead(broadcast);
        var firstRecipientItem = service.list(null, null, 0, 20).content().stream()
                .filter(item -> item.id().equals(broadcast)).findFirst().orElseThrow();
        assertThat(firstRecipientItem.readAt()).isNotNull();
        assertThat(service.unreadCount()).isZero();

        authenticate(org, UUID.randomUUID(), branch);
        var secondRecipientItem = service.list(null, null, 0, 20).content().stream()
                .filter(item -> item.id().equals(broadcast)).findFirst().orElseThrow();
        assertThat(secondRecipientItem.readAt()).isNull();
        assertThat(service.unreadCount()).isEqualTo(1);
    }

    @Test
    void individualClearIsPersistedOnlyForTheAuthenticatedBroadcastRecipient() {
        UUID org = UUID.randomUUID();
        UUID firstUser = UUID.randomUUID();
        UUID branch = UUID.randomUUID();
        createOrganization(org);
        authenticate(org, firstUser, branch);
        UUID broadcast = service.enqueue(event(org, branch, "BROADCAST_CLEAR_" + UUID.randomUUID()));

        service.clearOne(broadcast);

        assertThat(service.list(null, null, 0, 20).content())
                .extracting(value -> value.id()).doesNotContain(broadcast);
        assertThat(service.unreadCount()).isZero();

        authenticate(org, UUID.randomUUID(), branch);
        assertThat(service.list(null, null, 0, 20).content())
                .extracting(value -> value.id()).contains(broadcast);
        assertThat(service.unreadCount()).isEqualTo(1);
    }

    @Test
    void concurrentClearRequestsKeepOneMonotonicRecipientCursor() throws Exception {
        UUID org = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        UUID branch = UUID.randomUUID();
        createOrganization(org);
        UUID oldNotification = service.enqueue(event(org, branch, "OLD_" + UUID.randomUUID()));
        jdbc.update("update notifications set created_at = clock_timestamp() - interval '1 minute' where id = ?", oldNotification);

        var gate = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> clearAfterGate(gate, org, user, branch));
            var second = pool.submit(() -> clearAfterGate(gate, org, user, branch));
            gate.countDown();
            assertThat(first.get(10, TimeUnit.SECONDS)).isNotNull();
            assertThat(second.get(10, TimeUnit.SECONDS)).isNotNull();
        }

        assertThat(jdbc.queryForObject("select count(*) from notification_inbox_state where organization_id=? and user_id=? and scope_key=?",
                Integer.class, org, user, branch.toString())).isEqualTo(1);
        authenticate(org, user, branch);
        assertThat(service.list(null, null, 0, 100).content())
                .extracting(value -> value.id()).doesNotContain(oldNotification);
    }

    private Instant clearAfterGate(CountDownLatch gate, UUID org, UUID user, UUID branch) throws Exception {
        authenticate(org, user, branch);
        try {
            assertThat(gate.await(5, TimeUnit.SECONDS)).isTrue();
            return service.clearAll();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void scheduledNotificationIsNotDueBeforeItsSchedule() {
        UUID org = UUID.randomUUID();
        NotificationEvent future = new NotificationEvent(org, null, null, null,
                "EVT_" + UUID.randomUUID(), "IN_APP", null, null, Map.of(), "t", "b",
                Instant.now().plusSeconds(3600));
        UUID id = service.enqueue(future);

        boolean due = repository.findDue(Instant.now(), PageRequest.of(0, 100)).stream()
                .anyMatch(notification -> notification.getId().equals(id));
        assertThat(due).isFalse();
        assertThat(deliveryService.dispatch(id)).isEqualTo(DeliveryOutcome.SKIPPED);
    }

    private int count(UUID organizationId, String eventType) {
        return Objects.requireNonNull(jdbc.queryForObject(
                "SELECT count(*) FROM notifications WHERE organization_id = ? AND event_type = ?",
                Integer.class, organizationId, eventType), "Notification count must not be null");
    }

    private void createOrganization(UUID organizationId) {
jdbc.update("insert into organizations(id,name,code,slug,email,timezone,currency_code,status,created_at,updated_at) values (?, 'Organization', ?, ?, ?, 'UTC','INR','ACTIVE',now(),now())",
                organizationId, organizationId.toString(), organizationId.toString().replace("-",""), organizationId.toString()+"@example.test");
    }

    private static NotificationEvent event(UUID organizationId, String eventType, String channel, String recipient) {
        return new NotificationEvent(organizationId, null, null, null, eventType, channel, recipient,
                null, Map.of(), "Title", "Body", null);
    }

    private static NotificationEvent event(UUID organizationId, UUID branchId, String eventType) {
        return new NotificationEvent(organizationId, branchId, null, null, eventType, "IN_APP", null,
                null, Map.of(), "Title", "Body", null);
    }

    private static void authenticate(UUID organizationId) {
        authenticate(organizationId, UUID.randomUUID(), UUID.randomUUID());
    }

    private static void authenticate(UUID organizationId, UUID userId, UUID branchId) {
        SecurityContextHolder.getContext().setAuthentication(new HmsAuthenticationToken(
                new AuthenticatedUser(userId, organizationId,
                        branchId, Set.of("ADMIN"), Set.of(), 0), List.of(), null));
    }

    private static void authenticatePlatform(UUID userId) {
        SecurityContextHolder.getContext().setAuthentication(new HmsAuthenticationToken(
                new AuthenticatedUser(userId, null, null, Set.of("SUPER_ADMIN"), Set.of(), 0),
                List.of(), null));
    }
}
