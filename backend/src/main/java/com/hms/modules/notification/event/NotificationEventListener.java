package com.hms.modules.notification.event;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.UUID;
import java.util.concurrent.Executor;

import com.hms.modules.notification.service.NotificationDispatchService;
import com.hms.modules.notification.service.NotificationService;
/**
 * Writes the durable queue in the business transaction. External delivery runs after commit;
 * provider failure cannot roll back business data and process failure cannot lose the queued row.
 */
@Component
public class NotificationEventListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventListener.class);

    private final NotificationService notificationService;
    private final NotificationDispatchService dispatchService;
    private final Executor executor;

    @org.springframework.beans.factory.annotation.Value("${hms.notification.immediate-dispatch.enabled:true}")
    private boolean immediateDispatchEnabled = true;

    public NotificationEventListener(NotificationService notificationService,
                                     NotificationDispatchService dispatchService,
                                     @Qualifier("applicationTaskExecutor") Executor executor) {
        this.notificationService = notificationService;
        this.dispatchService = dispatchService;
        this.executor = executor;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    public void onCommitted(NotificationEvent event) {
        UUID notificationId = notificationService.enqueue(event);
        if (!immediateDispatchEnabled) return;
        Runnable dispatch = () -> {
          try {
            executor.execute(() -> {
                try {
                    dispatchService.dispatchOne(notificationId);
                } catch (RuntimeException exception) {
                    log.warn("Immediate notification dispatch failed; the queue will retry", exception);
                }
            });
          } catch (RuntimeException exception) {
            log.warn("Immediate notification scheduling failed; durable queue will retry");
          }
        };
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override public void afterCommit() { dispatch.run(); }
                    });
        } else {
            dispatch.run();
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_ROLLBACK)
    public void onRolledBack(NotificationEvent event) {
        log.debug("Notification event dropped because its business transaction rolled back");
    }
}
