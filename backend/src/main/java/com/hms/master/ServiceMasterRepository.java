package com.hms.master;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ServiceMasterRepository extends JpaRepository<ServiceMaster, UUID> {

    Page<ServiceMaster> findByStatus(String status, Pageable pageable);

    Page<ServiceMaster> findByDepartmentId(UUID departmentId, Pageable pageable);

    Page<ServiceMaster> findByStatusAndDepartmentId(String status, UUID departmentId, Pageable pageable);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);
}
