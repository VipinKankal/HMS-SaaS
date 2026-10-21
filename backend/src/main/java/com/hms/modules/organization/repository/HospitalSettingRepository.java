package com.hms.modules.organization.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.organization.entity.HospitalSetting;
public interface HospitalSettingRepository extends JpaRepository<HospitalSetting, UUID> {

    Optional<HospitalSetting> findByOrganizationId(UUID organizationId);
}