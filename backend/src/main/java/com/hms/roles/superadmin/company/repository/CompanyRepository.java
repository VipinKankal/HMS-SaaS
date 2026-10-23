package com.hms.roles.superadmin.company.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

import com.hms.roles.superadmin.company.entity.Company;
public interface CompanyRepository extends JpaRepository<Company, UUID> {

    Page<Company> findByStatus(String status, Pageable pageable);

    Optional<Company> findByCode(String code);

    boolean existsByCode(String code);
}
