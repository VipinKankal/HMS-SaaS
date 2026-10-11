package com.hms.master;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface ServiceMasterRepository extends JpaRepository<ServiceMaster, UUID> {
}