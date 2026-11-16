package com.hms.modules.subscription.repository;

import com.hms.modules.subscription.entity.SubscriptionActivation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.UUID;
import java.util.List;
import java.util.Optional;

@Repository
public interface SubscriptionActivationRepository extends JpaRepository<SubscriptionActivation, UUID> {

    Optional<SubscriptionActivation> findBySubscriptionId(UUID subscriptionId);

    List<SubscriptionActivation> findByOrganizationId(UUID organizationId);

    boolean existsBySubscriptionId(UUID subscriptionId);
}
