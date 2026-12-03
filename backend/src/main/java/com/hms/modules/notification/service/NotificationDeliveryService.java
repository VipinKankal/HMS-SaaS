package com.hms.modules.notification.service;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

import com.hms.common.exception.BusinessRuleException;
import com.hms.modules.notification.dto.request.NotificationPayload;
import com.hms.modules.notification.entity.Notification;
import com.hms.modules.notification.provider.NotificationProvider;
import com.hms.modules.notification.provider.NotificationProviderRegistry;
import com.hms.modules.invitation.service.HospitalOwnerInvitationService;
/**
 * Performs a single delivery attempt for one notification.
 *
 * <p>The attempt is claimed atomically (PENDING -> SENDING) in a short transaction, the provider is
 * invoked outside any database lock, and the result is finalized in a second transaction. A provider
 * failure never rolls back the originating business transaction because delivery runs after commit,
 * in its own transaction (spec 39, 53, 54).</p>
 */
@Service
public class NotificationDeliveryService {

    private final NotificationDeliveryStore store;
    private final NotificationProviderRegistry providerRegistry;
    private final HospitalOwnerInvitationService invitationService;
    private final com.hms.modules.auth.service.TenantUrlBuilder tenantUrls;

    public NotificationDeliveryService(NotificationDeliveryStore store,
                                       NotificationProviderRegistry providerRegistry,
                                       HospitalOwnerInvitationService invitationService,
                                       com.hms.modules.auth.service.TenantUrlBuilder tenantUrls) {
        this.store = store;
        this.providerRegistry = providerRegistry;
        this.invitationService = invitationService;
        this.tenantUrls = tenantUrls;
    }

    public DeliveryOutcome dispatch(UUID notificationId) {
        if (!store.claim(notificationId)) {
            return DeliveryOutcome.SKIPPED;
        }
        Notification notification = store.load(notificationId);
        if (notification == null) {
            return DeliveryOutcome.SKIPPED;
        }

        String channel = notification.getChannel() == null ? "IN_APP" : notification.getChannel();
        String providerName = null;
        try {
            requireRecipient(channel, notification.getRecipient());
            NotificationProvider provider = providerRegistry.resolve(channel);
            providerName = provider.name();
            String body = notification.getBody();
            String markerSource = body == null ? "" : body;
            java.util.regex.Matcher invitationMarker = java.util.regex.Pattern
                    .compile("__HMS_INVITATION_URL_([0-9a-fA-F-]{36})__").matcher(markerSource);
            if (invitationMarker.find()) {
                String marker = invitationMarker.group();
                UUID invitationId = UUID.fromString(invitationMarker.group(1));
                while (invitationMarker.find()) {
                    if (!marker.equals(invitationMarker.group())) throw new IllegalArgumentException("Inconsistent invitation markers");
                }
                if (markerSource.replace(marker, "").contains("__HMS_INVITATION_URL_"))
                    throw new IllegalArgumentException("Invalid invitation marker");
                String url = invitationService.transientInviteUrl(invitationId);
                tenantUrls.validateInvitationUrl(url);
                body = markerSource.replace(marker, "EMAIL".equalsIgnoreCase(channel)
                        ? NotificationTemplateRenderer.escapeHtml(url) : url);
            } else if (body != null && body.contains("__HMS_INVITATION_URL_")) {
                throw new IllegalArgumentException("Invalid invitation marker");
            }
            String messageId = provider.send(channel, notification.getRecipient(),
                    new NotificationPayload(notification.getTitle(), body, Map.of()));
            store.markSent(notificationId, providerName, messageId);
            return DeliveryOutcome.SENT;
        } catch (Exception exception) {
            store.markFailed(notificationId, providerName, describe(exception));
            return DeliveryOutcome.FAILED;
        }
    }

    private static void requireRecipient(String channel, String recipient) {
        boolean needsRecipient = !"IN_APP".equalsIgnoreCase(channel);
        if (needsRecipient && (recipient == null || recipient.isBlank())) {
            throw new BusinessRuleException("NOTIFICATION_RECIPIENT_REQUIRED",
                    "A recipient address is required for the " + channel + " channel");
        }
    }

    private static String describe(Exception exception) {
        String message = exception.getClass().getSimpleName();
        if (exception.getMessage() != null && !exception.getMessage().isBlank()) {
            message = message + ": " + exception.getMessage();
        }
        return message.length() > 1000 ? message.substring(0, 1000) : message;
    }

    public enum DeliveryOutcome {
        SENT, FAILED, SKIPPED
    }
}
