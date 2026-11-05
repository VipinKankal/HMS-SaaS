package com.hms.modules.laboratory.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.UUID;
import com.hms.modules.laboratory.entity.LabPackageCompositionItem;
import com.hms.modules.laboratory.entity.LabPackageCompositionItemId;

public interface LabPackageCompositionItemRepository extends JpaRepository<LabPackageCompositionItem, LabPackageCompositionItemId> {

    List<LabPackageCompositionItem> findByCompositionVersionId(UUID compositionVersionId);

    @Query("select count(i) from LabPackageCompositionItem i where i.compositionVersionId = :versionId and i.testId = :testId")
    Long countByVersionAndTest(@Param("versionId") UUID versionId, @Param("testId") UUID testId);

    @Query("delete from LabPackageCompositionItem i where i.compositionVersionId = :versionId")
    void deleteByCompositionVersionId(@Param("versionId") UUID versionId);
}
