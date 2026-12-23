package com.hms.modules.caretemplate.repository;

import com.hms.modules.caretemplate.entity.CareTemplate;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CareTemplateRepository extends JpaRepository<CareTemplate, UUID> {
    @EntityGraph(attributePaths = "medicines")
    List<CareTemplate> findAllByOrganizationIdAndBranchIdAndOwnerUserIdOrderByUpdatedAtDesc(
            UUID organizationId, UUID branchId, UUID ownerUserId);

    @EntityGraph(attributePaths = "medicines")
    Optional<CareTemplate> findByIdAndOrganizationIdAndBranchIdAndOwnerUserId(
            UUID id, UUID organizationId, UUID branchId, UUID ownerUserId);
}
