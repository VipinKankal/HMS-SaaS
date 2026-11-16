package com.hms.modules.hospitalurl.repository;

import com.hms.modules.hospitalurl.entity.HospitalUrl;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.UUID;
import java.util.List;
import java.util.Optional;

@Repository
public interface HospitalUrlRepository extends JpaRepository<HospitalUrl, UUID> {

    Optional<HospitalUrl> findByOrganizationId(UUID organizationId);

    Optional<HospitalUrl> findByUrlSlug(String urlSlug);

    List<HospitalUrl> findByStatus(String status);

    boolean existsByUrlSlug(String urlSlug);

    boolean existsByOrganizationId(UUID organizationId);
}
