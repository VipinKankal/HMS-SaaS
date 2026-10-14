package com.hms.organization.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

import com.hms.organization.entity.HospitalSetting;
public interface HospitalSettingRepository extends JpaRepository<HospitalSetting, UUID> {

    Optional<HospitalSetting> findByOrganizationId(UUID organizationId);
}