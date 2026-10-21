package com.hms.modules.notification;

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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hms.security.AuthenticatedUser;
import com.hms.security.HmsAuthenticationToken;
import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.event.NotificationEventPublisher;
import com.hms.modules.notification.repository.NotificationRepository;
import com.hms.modules.notification.service.NotificationDeliveryService;
import com.hms.modules.notification.service.NotificationService;
@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=validate", "logging.level.root=WARN"})
@EnabledIf("databaseAvailable")
class NotificationIntegrationTests {

    static boolean databaseAvailable() { return PostgresTestDatabase.available(); }

    @DynamicPropertySource static void database(DynamicPropertyRegistry properties) {
        PostgresTestDatabase.configure(properties);
    }

    @Autowired NotificationService service;
    @Autowired NotificationDeliveryService deliveryService;
    @Autowired NotificationEventPublisher publisher;
    @Autowired NotificationRepository repository;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactions;
    @Autowired jakarta.persistence.EntityManager entityManager;

    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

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
                String.class, org, committed)).isIn("PENDING", "SENDING", "SENT", "FAILED");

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
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM notification_logs WHERE notification_id = ? AND status = 'SUCCESS'",
                Integer.class, id)).isEqualTo(1);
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
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM notification_logs WHERE notification_id = ? AND status = 'FAILED'",
                Integer.class, id)).isEqualTo(3);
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

    private static NotificationEvent event(UUID organizationId, String eventType, String channel, String recipient) {
        return new NotificationEvent(organizationId, null, null, null, eventType, channel, recipient,
                null, Map.of(), "Title", "Body", null);
    }

    private static void authenticate(UUID organizationId) {
        SecurityContextHolder.getContext().setAuthentication(new HmsAuthenticationToken(
                new AuthenticatedUser(UUID.randomUUID(), UUID.randomUUID(), organizationId,
                        UUID.randomUUID(), Set.of("ADMIN"), Set.of(), 0), List.of(), null));
    }
}
