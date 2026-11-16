package com.hms.modules.email.repository;

import com.hms.modules.email.entity.EmailDeliveryAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.UUID;
import java.util.List;

@Repository
public interface EmailDeliveryAttemptRepository extends JpaRepository<EmailDeliveryAttempt, UUID> {

    List<EmailDeliveryAttempt> findByEmailOutboxIdOrderByAttemptNumberAsc(UUID emailOutboxId);
}
