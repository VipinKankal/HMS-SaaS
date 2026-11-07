package com.hms.roles.superadmin.addons.repository;

import com.hms.roles.superadmin.addons.entity.AddOnAssignment;
import java.util.UUID;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AddOnAssignmentRepository extends JpaRepository<AddOnAssignment, UUID> {
    long countByAddOnId(UUID addOnId);
    long countByAddOnIdAndStatus(UUID addOnId, String status);
    List<AddOnAssignment> findBySubscriptionIdOrderByCreatedAtDesc(UUID subscriptionId);
    boolean existsBySubscriptionIdAndAddOnId(UUID subscriptionId, UUID addOnId);
}
