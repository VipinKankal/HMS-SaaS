package com.hms.modules.notification.mapper;

import com.hms.modules.notification.dto.response.NotificationLogResponse;
import com.hms.modules.notification.dto.response.NotificationResponse;
import com.hms.modules.notification.dto.response.NotificationTemplateResponse;
import com.hms.modules.notification.entity.Notification;
import com.hms.modules.notification.entity.NotificationLog;
import com.hms.modules.notification.entity.NotificationTemplate;
public final class NotificationMapper {

    private NotificationMapper() { }

    public static NotificationResponse toResponse(Notification entity) {
        return toResponse(entity, entity == null ? null : entity.getReadAt());
    }

    public static NotificationResponse toResponse(Notification entity, java.time.Instant readAt) {
        if (entity == null) {
            return null;
        }
        return new NotificationResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getUserId(),
                entity.getPatientId(),
                entity.getEventType(),
                entity.getChannel(),
                entity.getRecipient(),
                entity.getTitle(),
                entity.getBody(),
                entity.getStatus(),
                entity.getAttemptCount(),
                entity.getMaxAttempts(),
                entity.getScheduledAt(),
                entity.getSentAt(),
                readAt,
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static NotificationTemplateResponse toTemplateResponse(NotificationTemplate entity) {
        if (entity == null) {
            return null;
        }
        return new NotificationTemplateResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getCode(),
                entity.getChannel(),
                entity.getSubjectTemplate(),
                entity.getBodyTemplate(),
                entity.getLanguageCode(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static NotificationLogResponse toLogResponse(NotificationLog entity) {
        if (entity == null) {
            return null;
        }
        return new NotificationLogResponse(
                entity.getId(),
                entity.getNotificationId(),
                entity.getProviderName(),
                entity.getProviderMessageId(),
                entity.getAttemptNumber(),
                entity.getStatus(),
                entity.getResponseCode(),
                entity.getResponseMessage(),
                entity.getAttemptedAt());
    }
}
