package com.hms.user.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.user.entity.User;
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findFirstByEmailIgnoreCase(String email);

    List<User> findTop2ByEmailIgnoreCase(String email);
    List<User> findTop2ByEmailIgnoreCaseAndOrganizationId(String email, UUID organizationId);

    Optional<User> findFirstByEmailIgnoreCaseAndStatus(String email, String status);

    List<User> findByOrganizationIdOrderByFirstNameAsc(UUID organizationId);

    boolean existsByEmailIgnoreCaseAndOrganizationId(String email, UUID organizationId);

    Page<User> findByStatus(String status, Pageable pageable);

    Page<User> findByOrganizationId(UUID organizationId, Pageable pageable);

    Page<User> findByOrganizationIdAndStatus(UUID organizationId, String status, Pageable pageable);
}
