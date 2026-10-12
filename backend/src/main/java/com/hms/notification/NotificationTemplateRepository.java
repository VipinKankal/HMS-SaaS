package com.hms.notification;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface NotificationTemplateRepository extends JpaRepository<NotificationTemplate, UUID> {

    @Query("""
            select t from NotificationTemplate t
            where t.code = :code and t.channel = :channel and t.status = 'ACTIVE'
              and (t.organizationId is null or t.organizationId = :organizationId)
            order by t.organizationId nulls last
            """)
    Optional<NotificationTemplate> findActive(@Param("code") String code,
                                              @Param("channel") String channel,
                                              @Param("organizationId") UUID organizationId);
}