package com.hms.roles.superadmin.addons.repository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import com.hms.roles.superadmin.addons.entity.AddOn;
public interface AddOnRepository extends JpaRepository<AddOn, UUID> {
    Page<AddOn> findByCompanyId(UUID companyId, Pageable pageable);
    Page<AddOn> findByCompanyIdAndStatus(UUID companyId, String status, Pageable pageable);
    Optional<AddOn> findByCompanyIdAndCode(UUID companyId, String code);
}
