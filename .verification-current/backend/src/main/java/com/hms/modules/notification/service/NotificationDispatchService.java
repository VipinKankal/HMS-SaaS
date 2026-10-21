package com.hms.modules.notification.service;

import com.hms.modules.notification.service.NotificationDeliveryService.DeliveryOutcome;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hms.security.tenant.TenantContext;
import com.hms.security.tenant.TenantContextHolder;
import com.hms.modules.notification.entity.Notification;
import com.hms.modules.notification.repository.NotificationRepository;
/**
 * Durable queue drain. Each notification is dispatched with its tenant context bound so that any
 * background work preserves company/organization/branch/user scope (spec 56).
 */
@Service
public class NotificationDispatchService {

    private static final int MAX_BATCH = 100;

    private final NotificationRepository repository;
    private final NotificationDeliveryService deliveryService;

    public NotificationDispatchService(NotificationRepository repository,
                                       NotificationDeliveryService deliveryService) {
        this.repository = repository;
        this.deliveryService = deliveryService;
    }

    public DeliveryOutcome dispatchOne(UUID notificationId) {
        Notification notification = repository.findById(notificationId).orElse(null);
        if (notification == null) {
            return DeliveryOutcome.SKIPPED;
        }
        return withTenant(notification, () -> deliveryService.dispatch(notificationId));
    }

    public int dispatchDue(int limit) {
        int effectiveLimit = Math.max(1, Math.min(limit, MAX_BATCH));
        List<Notification> due = repository.findDue(Instant.now(), PageRequest.of(0, effectiveLimit));
        int delivered = 0;
        for (Notification notification : due) {
            DeliveryOutcome outcome = withTenant(notification, () -> deliveryService.dispatch(notification.getId()));
            if (outcome == DeliveryOutcome.SENT) {
                delivered++;
            }
        }
        return delivered;
    }

    private <T> T withTenant(Notification notification, java.util.function.Supplier<T> action) {
        boolean previouslyBound = TenantContextHolder.current().isPresent();
        if (!previouslyBound) {
            TenantContextHolder.set(new TenantContext(null, notification.getOrganizationId(),
                    notification.getBranchId(), notification.getUserId()));
        }
        try {
            return action.get();
        } finally {
            if (!previouslyBound) {
                TenantContextHolder.clear();
            }
        }
    }
}
