package com.hms.modules.opd.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.response.PageResponse;
import com.hms.modules.opd.dto.request.VisitTypeRequest;
import com.hms.modules.opd.dto.response.VisitTypeResponse;
import com.hms.modules.opd.entity.VisitType;
import com.hms.modules.opd.mapper.VisitTypeMapper;
import com.hms.modules.opd.repository.VisitTypeRepository;
@Service
public class VisitTypeService {

    private static final String NOT_FOUND_CODE = "VISIT_TYPE_NOT_FOUND";
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final VisitTypeRepository repository;
    private final com.hms.security.AuthorizationService authorization;

    public VisitTypeService(VisitTypeRepository repository, com.hms.security.AuthorizationService authorization) {
        this.repository = repository;
        this.authorization=authorization;
    }

    @Transactional(readOnly = true)
    public PageResponse<VisitTypeResponse> list(String status, int page, int size) {
        authorization.requirePermission("OPD_VIEW");
        PageRequest pageRequest = PageRequest.of(
                Math.max(page, 0),
                normalizedSize(size),
                Sort.by(Sort.Direction.ASC, PropertyPaths.path(VisitType::getName)));
        Page<VisitType> results = repository.search(authorization.requireOrganizationId(),status,pageRequest);
        return PageResponse.from(results, VisitTypeMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public VisitTypeResponse get(UUID id) {
        authorization.requirePermission("OPD_VIEW");
        return VisitTypeMapper.toResponse(require(id));
    }

    @Transactional
    public VisitTypeResponse create(VisitTypeRequest request) {
        authorization.requirePermission("VISIT_TYPE_MANAGE");
        VisitType entity = new VisitType();
        VisitTypeMapper.apply(entity, request);
        entity.setOrganizationId(authorization.requireOrganizationId());
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return VisitTypeMapper.toResponse(repository.save(entity));
    }

    @Transactional
    public VisitTypeResponse update(UUID id, VisitTypeRequest request) {
        authorization.requirePermission("VISIT_TYPE_MANAGE");
        VisitType entity = require(id);
        VisitTypeMapper.apply(entity, request);
        entity.setUpdatedAt(Instant.now());
        return VisitTypeMapper.toResponse(repository.save(entity));
    }

    private VisitType require(UUID id) {
        return repository.findById(id).filter(t -> authorization.requireOrganizationId().equals(t.getOrganizationId())).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Visit type not found"));
    }

    private static int normalizedSize(int size) {
        if (size <= 0) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(size, MAX_PAGE_SIZE);
    }
}
