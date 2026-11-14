package com.hms.modules.notification.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.modules.notification.entity.Notification;
import com.hms.modules.notification.entity.NotificationLog;
import com.hms.modules.notification.repository.NotificationLogRepository;
import com.hms.modules.notification.repository.NotificationRepository;
/**
 * Transactional persistence for notification delivery. Kept separate from the orchestrator so the
 * provider call runs outside any database transaction and no transaction manager is required when
 * the persistence auto-configuration is absent (database-free context tests).
 */
@Service
public class NotificationDeliveryStore {

    static final String STATUS_PENDING = "PENDING";
    static final String STATUS_SENT = "SENT";
    static final String STATUS_FAILED = "FAILED";

    private static final int BACKOFF_BASE_SECONDS = 60;
    private static final int DEFAULT_MAX_ATTEMPTS = 3;

    private final NotificationRepository repository;
    private final NotificationLogRepository logRepository;

    public NotificationDeliveryStore(NotificationRepository repository,
                                     NotificationLogRepository logRepository) {
        this.repository = repository;
        this.logRepository = logRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean claim(UUID notificationId) {
        return repository.claimForDelivery(notificationId, Instant.now()) == 1;
    }

    @Transactional(readOnly = true)
    public Notification load(UUID notificationId) {
        return repository.findById(notificationId).orElse(null);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean requeueFailedEmail(UUID notificationId) {
        return repository.requeueFailedEmail(notificationId, Instant.now()) == 1;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markSent(UUID notificationId, String providerName, String messageId) {
        Notification notification = repository.findById(notificationId).orElseThrow();
        Instant now = Instant.now();
        notification.setStatus(STATUS_SENT);
        notification.setSentAt(now);
        notification.setNextAttemptAt(null);
        notification.setLastError(null);
        notification.setUpdatedAt(now);
        repository.save(notification);
        writeLog(notification, providerName, "SUCCESS", "200", messageId, null, now);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(UUID notificationId, String providerName, String error) {
        Notification notification = repository.findById(notificationId).orElseThrow();
        Instant now = Instant.now();
        int attempts = notification.getAttemptCount() == null ? 1 : notification.getAttemptCount();
        int maxAttempts = notification.getMaxAttempts() == null ? DEFAULT_MAX_ATTEMPTS : notification.getMaxAttempts();
        notification.setLastError(error);
        notification.setUpdatedAt(now);
        if (attempts >= maxAttempts) {
            notification.setStatus(STATUS_FAILED);
            notification.setNextAttemptAt(null);
        } else {
            notification.setStatus(STATUS_PENDING);
            notification.setNextAttemptAt(now.plusSeconds((long) BACKOFF_BASE_SECONDS * attempts));
        }
        repository.save(notification);
        writeLog(notification, providerName, "FAILED", null, null, error, now);
    }

    private void writeLog(Notification notification, String providerName, String status,
                          String responseCode, String messageId, String responseMessage, Instant now) {
        NotificationLog log = new NotificationLog();
        log.setNotificationId(notification.getId());
        log.setProviderName(providerName == null ? "unresolved" : providerName);
        log.setProviderMessageId(messageId);
        log.setAttemptNumber(notification.getAttemptCount());
        log.setStatus(status);
        log.setResponseCode(responseCode);
        log.setResponseMessage(responseMessage);
        log.setAttemptedAt(now);
        log.setCreatedAt(now);
        logRepository.save(log);
    }
}
