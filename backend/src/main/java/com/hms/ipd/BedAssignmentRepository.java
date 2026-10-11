package com.hms.ipd;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface BedAssignmentRepository extends JpaRepository<BedAssignment, UUID> {
}