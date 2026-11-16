package com.hms.modules.organization.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.organization.entity.Organization;
public interface OrganizationRepository extends JpaRepository<Organization, UUID> {

    List<Organization> findByStatusOrderByNameAsc(String status);

    Page<Organization> findByStatus(String status, Pageable pageable);

    boolean existsBySlug(String slug);
    Optional<Organization> findBySlugAndStatus(String slug, String status);
    boolean existsByEmailIgnoreCase(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Organization o where o.id = :id")
    Optional<Organization> findByIdForUpdate(@Param("id") UUID id);

    @Query("select o from Organization o where o.registrationStatus = :registrationStatus "
            + "and o.hospitalSetupStatus = :setupStatus and "
            + "(:search = '' or lower(o.name) like lower(concat('%', :search, '%')) "
            + "or lower(o.code) like lower(concat('%', :search, '%')) "
            + "or lower(o.city) like lower(concat('%', :search, '%')))")
    Page<Organization> findBranchSetupHospitals(@Param("registrationStatus") String registrationStatus,
            @Param("setupStatus") String setupStatus, @Param("search") String search, Pageable pageable);
}
