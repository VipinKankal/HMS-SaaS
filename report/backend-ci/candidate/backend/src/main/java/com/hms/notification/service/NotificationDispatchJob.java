package com.hms.modules.notification.service;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Durable queue worker. Drains due notifications and retries failed attempts with backoff. Each
 * delivery preserves tenant context (spec 56).
 */
@Component
@ConditionalOnProperty(prefix = "hms.notification.worker", name = "enabled", havingValue = "true",
        matchIfMissing = true)
public class NotificationDispatchJob {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatchJob.class);

    private final NotificationDispatchService dispatchService;
    private final int batchSize;

    public NotificationDispatchJob(NotificationDispatchService dispatchService,
                                   @Value("${hms.notification.worker.batch-size:50}") int batchSize) {
        this.dispatchService = dispatchService;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${hms.notification.worker.fixed-delay-ms:60000}",
            initialDelayString = "${hms.notification.worker.initial-delay-ms:60000}")
    public void drainQueue() {
        try {
            int delivered = dispatchService.dispatchDue(batchSize);
            if (delivered > 0) {
                log.debug("Notification worker delivered {} notification(s)", delivered);
            }
        } catch (RuntimeException exception) {
            log.warn("Notification worker iteration failed", exception);
        }
    }
}
