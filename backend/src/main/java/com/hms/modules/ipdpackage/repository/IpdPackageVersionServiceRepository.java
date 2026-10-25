package com.hms.modules.ipdpackage.repository;
import com.hms.modules.ipdpackage.entity.IpdPackageVersionService;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;
public interface IpdPackageVersionServiceRepository extends JpaRepository<IpdPackageVersionService,UUID> {
    List<IpdPackageVersionService> findByPackageVersionId(UUID versionId);
}
