package com.hms.roles.superadmin.features.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.roles.superadmin.features.entity.Feature;
public interface FeatureRepository extends JpaRepository<Feature, UUID> {

    List<Feature> findByIdIn(Collection<UUID> ids);

    List<Feature> findByCodeIn(Collection<String> codes);

    Optional<Feature> findByCode(String code);

    Page<Feature> findByStatus(String status, Pageable pageable);

    Page<Feature> findByCategory(String category, Pageable pageable);

    Page<Feature> findByStatusAndCategory(String status, String category, Pageable pageable);
}
