package com.hms.modules.notification.repository;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

import com.hms.modules.notification.entity.NotificationLog;
public interface NotificationLogRepository extends JpaRepository<NotificationLog, UUID> {

    @Query("""
            select l from NotificationLog l
            where (:notificationId is null or l.notificationId = :notificationId)
              and (:organizationId is null or l.notificationId in
                   (select n.id from Notification n where n.organizationId = :organizationId))
            """)
    Page<NotificationLog> search(@Param("organizationId") UUID organizationId,
                                 @Param("notificationId") UUID notificationId,
                                 Pageable pageable);
}
