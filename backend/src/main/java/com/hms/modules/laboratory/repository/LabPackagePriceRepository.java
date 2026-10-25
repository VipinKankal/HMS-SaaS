package com.hms.modules.laboratory.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.UUID;
import com.hms.modules.laboratory.entity.LabPackagePrice;

public interface LabPackagePriceRepository extends JpaRepository<LabPackagePrice, UUID> {

    @Query("select coalesce(max(p.versionNumber), 0) + 1 from LabPackagePrice p"
        + " where p.organizationId = :org and p.packageId = :packageId"
        + " and p.compositionVersionId = :compositionVersionId"
        + " and (:branchId is null or p.branchId = :branchId)")
    Integer nextVersionNumber(
        @Param("org") UUID organizationId,
        @Param("packageId") UUID packageId,
        @Param("compositionVersionId") UUID compositionVersionId,
        @Param("branchId") UUID branchId);

    @Query("select p from LabPackagePrice p where p.organizationId = :org and p.packageId = :packageId"
        + " and (:compositionVersion is null or p.compositionVersionId in"
        + " (select v.id from LabPackageCompositionVersion v"
        + " where v.packageId = :packageId and v.versionNumber = :compositionVersion))"
        + " and (:branch is null or p.branchId = :branch)"
        + " order by p.effectiveFrom desc, p.createdAt desc")
    List<LabPackagePrice> findByPackageAndComposition(
        @Param("org") UUID organizationId,
        @Param("packageId") UUID packageId,
        @Param("compositionVersion") Integer compositionVersion,
        @Param("branch") UUID branch);
}
