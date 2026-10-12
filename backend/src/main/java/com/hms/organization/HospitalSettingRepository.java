package com.hms.organization;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface HospitalSettingRepository extends JpaRepository<HospitalSetting, UUID> {

    Optional<HospitalSetting> findByOrganizationId(UUID organizationId);
}