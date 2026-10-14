package com.hms.notification.mapper;

import com.hms.notification.dto.response.NotificationLogResponse;
import com.hms.notification.dto.response.NotificationResponse;
import com.hms.notification.dto.response.NotificationTemplateResponse;
import com.hms.notification.entity.Notification;
import com.hms.notification.entity.NotificationLog;
import com.hms.notification.entity.NotificationTemplate;
public final class NotificationMapper {

    private NotificationMapper() { }

    public static NotificationResponse toResponse(Notification entity) {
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
                entity.getReadAt(),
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
