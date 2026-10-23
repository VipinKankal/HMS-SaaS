package com.hms.roles.superadmin.features.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.roles.superadmin.features.dto.FeatureRequest;
import com.hms.roles.superadmin.features.dto.FeatureResponse;
import com.hms.roles.superadmin.features.entity.Feature;
import com.hms.roles.superadmin.features.mapper.FeatureMapper;
import com.hms.roles.superadmin.features.repository.FeatureRepository;
@Service
public class FeatureService {

    private static final String NOT_FOUND_CODE = "FEATURE_NOT_FOUND";
    private static final String DUPLICATE_CODE = "FEATURE_CODE_DUPLICATE";

    private final FeatureRepository repository;
    private final com.hms.security.PlatformAccessService access;

    public FeatureService(FeatureRepository repository, com.hms.security.PlatformAccessService access) {
        this.repository = repository;
        this.access=access;
    }

    @Transactional(readOnly = true)
    public PageResponse<FeatureResponse> list(String status, String category, int page, int size) {
        access.requireAdministrator();
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, PropertyPaths.path(Feature::getName)));
        boolean hasStatus = status != null && !status.isBlank();
        boolean hasCategory = category != null && !category.isBlank();
        Page<Feature> results;
        if (hasStatus && hasCategory) {
            results = repository.findByStatusAndCategory(status, category, pageable);
        } else if (hasStatus) {
            results = repository.findByStatus(status, pageable);
        } else if (hasCategory) {
            results = repository.findByCategory(category, pageable);
        } else {
            results = repository.findAll(pageable);
        }
        return PageResponse.from(results, FeatureMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public FeatureResponse get(UUID id) {
        access.requireAdministrator();
        return FeatureMapper.toResponse(require(id));
    }

    @Transactional
    public FeatureResponse create(FeatureRequest request) {
        access.requireSuperAdministrator();
        ensureUniqueCode(request.code(), null);
        Feature feature = new Feature();
        FeatureMapper.apply(feature, request);
        return FeatureMapper.toResponse(repository.save(feature));
    }

    @Transactional
    public FeatureResponse update(UUID id, FeatureRequest request) {
        access.requireSuperAdministrator();
        Feature feature = require(id);
        ensureUniqueCode(request.code(), id);
        FeatureMapper.apply(feature, request);
        return FeatureMapper.toResponse(repository.save(feature));
    }

    private void ensureUniqueCode(String code, UUID excludeId) {
        repository.findByCode(code).ifPresent(existing -> {
            if (excludeId == null || !existing.getId().equals(excludeId)) {
                throw new ConflictException(DUPLICATE_CODE, "A feature with the same code already exists");
            }
        });
    }

    private Feature require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Feature not found"));
    }
}
