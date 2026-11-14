package com.hms.modules.timeline.repository;

import com.hms.modules.timeline.entity.UnifiedAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.UUID;
import java.util.List;

@Repository
public interface UnifiedAuditEventRepository extends JpaRepository<UnifiedAuditEvent, UUID> {

    List<UnifiedAuditEvent> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);

    List<UnifiedAuditEvent> findByBranchIdOrderByCreatedAtDesc(UUID branchId);

    List<UnifiedAuditEvent> findByCorrelationIdOrderByCreatedAtDesc(UUID correlationId);

    List<UnifiedAuditEvent> findByActorIdOrderByCreatedAtDesc(UUID actorId);
}
