package com.hms.modules.email.repository;

import com.hms.modules.email.entity.EmailOutbox;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.UUID;
import java.util.List;

@Repository
public interface EmailOutboxRepository extends JpaRepository<EmailOutbox, UUID> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select e from EmailOutbox e where e.id = :id")
    java.util.Optional<EmailOutbox> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);

    List<EmailOutbox> findByStatusOrderByScheduledAtAsc(String status);

    List<EmailOutbox> findByCorrelationIdAndCorrelationType(UUID correlationId, String correlationType);

    List<EmailOutbox> findByOrganizationIdAndStatus(UUID organizationId, String status);
}
