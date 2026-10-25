package com.hms.modules.ipdpackage.repository;
import com.hms.modules.ipdpackage.entity.IpdPackageVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
public interface IpdPackageVersionRepository extends JpaRepository<IpdPackageVersion,UUID> {
    List<IpdPackageVersion> findByPackageIdOrderByVersionNumberDesc(UUID id);
    Optional<IpdPackageVersion> findByPackageIdAndVersionNumber(UUID id,Integer number);
}
