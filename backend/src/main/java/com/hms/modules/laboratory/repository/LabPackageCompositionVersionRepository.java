package com.hms.modules.laboratory.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import com.hms.modules.laboratory.entity.LabPackageCompositionVersion;

public interface LabPackageCompositionVersionRepository extends JpaRepository<LabPackageCompositionVersion, UUID> {

    List<LabPackageCompositionVersion> findByPackageIdOrderByVersionNumberDesc(UUID packageId);

    Optional<LabPackageCompositionVersion> findByPackageIdAndVersionNumber(UUID packageId, Integer versionNumber);

    @Query("select max(cv.versionNumber) from LabPackageCompositionVersion cv where cv.packageId = :packageId")
    Integer maxVersionNumber(@Param("packageId") UUID packageId);
}
