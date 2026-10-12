package com.hms.company;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CompanyRepository extends JpaRepository<Company, UUID> {

    Page<Company> findByStatus(String status, Pageable pageable);

    Optional<Company> findByCode(String code);

    boolean existsByCode(String code);
}
