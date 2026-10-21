package com.hms.modules.clinical.service;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.modules.clinical.dto.request.DiagnosisMasterRequest;
import com.hms.modules.clinical.dto.response.DiagnosisMasterResponse;
import com.hms.modules.clinical.entity.DiagnosisMaster;
import com.hms.modules.clinical.mapper.DiagnosisMasterMapper;
import com.hms.modules.clinical.repository.DiagnosisMasterRepository;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.response.PageResponse;
@Service
public class DiagnosisMasterService {

    private static final String NOT_FOUND_CODE = "DIAGNOSIS_MASTER_NOT_FOUND";
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final DiagnosisMasterRepository repository;
    private final com.hms.security.AuthorizationService authorization;

    public DiagnosisMasterService(DiagnosisMasterRepository repository, com.hms.security.AuthorizationService authorization) {
        this.repository = repository;
        this.authorization = authorization;
    }

    @Transactional(readOnly = true)
    public PageResponse<DiagnosisMasterResponse> list(String status, int page, int size) {
        authorization.currentUser();
        PageRequest pageRequest = PageRequest.of(
                Math.max(page, 0),
                normalizedSize(size),
                Sort.by(Sort.Direction.ASC, PropertyPaths.path(DiagnosisMaster::getName)));
        Page<DiagnosisMaster> results = status == null || status.isBlank()
                ? repository.findAll(pageRequest)
                : repository.findByStatus(status, pageRequest);
        return PageResponse.from(results, DiagnosisMasterMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public DiagnosisMasterResponse get(UUID id) {
        authorization.currentUser();
        return DiagnosisMasterMapper.toResponse(require(id));
    }

    @Transactional
    public DiagnosisMasterResponse create(DiagnosisMasterRequest request) {
        authorization.requireRole("SUPER_ADMIN");
        DiagnosisMaster entity = new DiagnosisMaster();
        DiagnosisMasterMapper.apply(entity, request);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return DiagnosisMasterMapper.toResponse(repository.save(entity));
    }

    @Transactional
    public DiagnosisMasterResponse update(UUID id, DiagnosisMasterRequest request) {
        authorization.requireRole("SUPER_ADMIN");
        DiagnosisMaster entity = require(id);
        DiagnosisMasterMapper.apply(entity, request);
        entity.setUpdatedAt(Instant.now());
        return DiagnosisMasterMapper.toResponse(repository.save(entity));
    }

    private DiagnosisMaster require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Diagnosis master not found"));
    }

    private static int normalizedSize(int size) {
        if (size <= 0) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(size, MAX_PAGE_SIZE);
    }
}
