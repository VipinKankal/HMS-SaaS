package com.hms.modules.opd.repository;

import com.hms.modules.opd.entity.OpdVisit;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.UUID;

public final class OpdVisitSpecifications {
    private OpdVisitSpecifications() {}

    public static Specification<OpdVisit> search(UUID organizationId, UUID branchId, UUID patientId,
            UUID doctorId, String status, Instant from, Instant to) {
        return (root, query, builder) -> {
            var predicates = new ArrayList<jakarta.persistence.criteria.Predicate>();
            predicates.add(builder.equal(root.get("organizationId"), organizationId));
            predicates.add(builder.equal(root.get("branchId"), branchId));
            if (patientId != null) predicates.add(builder.equal(root.get("patientId"), patientId));
            if (doctorId != null) predicates.add(builder.equal(root.get("doctorId"), doctorId));
            if (status != null) predicates.add(builder.equal(root.get("status"), status));
            if (from != null)
                predicates.add(builder.greaterThanOrEqualTo(root.<Instant>get("createdAt"), from));
            if (to != null) predicates.add(builder.lessThan(root.<Instant>get("createdAt"), to));
            return builder.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
    }
}
