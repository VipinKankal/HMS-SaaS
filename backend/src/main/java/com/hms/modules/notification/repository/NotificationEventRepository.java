package com.hms.modules.notification.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

import com.hms.modules.notification.entity.NotificationEvent;
public interface NotificationEventRepository extends JpaRepository<NotificationEvent, UUID> {

    List<NotificationEvent> findByOrganizationId(UUID organizationId, Pageable pageable);

    List<NotificationEvent> findByBranchId(UUID branchId, Pageable pageable);

    List<NotificationEvent> findByActionRequiredTrueOrderByCreatedAtDesc(Pageable pageable);

    @Query("select n from NotificationEvent n where n.correlationId = :correlationId order by n.createdAt desc")
    List<NotificationEvent> findByCorrelationId(UUID correlationId, Pageable pageable);
}
