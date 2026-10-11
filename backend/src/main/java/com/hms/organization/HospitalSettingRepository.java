package com.hms.organization;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface HospitalSettingRepository extends JpaRepository<HospitalSetting, UUID> {
}