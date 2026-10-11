package com.hms.notification;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface NotificationTemplateRepository extends JpaRepository<NotificationTemplate, UUID> {
}