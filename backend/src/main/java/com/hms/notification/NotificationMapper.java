package com.hms.notification;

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
