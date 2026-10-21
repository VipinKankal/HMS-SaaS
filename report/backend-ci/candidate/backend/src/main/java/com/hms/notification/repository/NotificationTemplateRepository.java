package com.hms.modules.notification.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

import com.hms.modules.notification.entity.NotificationTemplate;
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

    @Query("""
            select t from NotificationTemplate t
            where (t.organizationId is null or t.organizationId = :organizationId)
            """)
    Page<NotificationTemplate> search(@Param("organizationId") UUID organizationId, Pageable pageable);
}