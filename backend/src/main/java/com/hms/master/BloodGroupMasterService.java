package com.hms.master;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.response.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class BloodGroupMasterService {

    private static final String NOT_FOUND_CODE = "BLOOD_GROUP_MASTER_NOT_FOUND";
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final BloodGroupMasterRepository repository;

    public BloodGroupMasterService(BloodGroupMasterRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public PageResponse<BloodGroupMasterResponse> list(String status, int page, int size) {
        PageRequest pageRequest = PageRequest.of(
                Math.max(page, 0),
                normalizedSize(size),
                Sort.by(Sort.Direction.ASC, "name"));
        Page<BloodGroupMaster> results = status == null || status.isBlank()
                ? repository.findAll(pageRequest)
                : repository.findByStatus(status, pageRequest);
        return PageResponse.from(results, BloodGroupMasterMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public BloodGroupMasterResponse get(UUID id) {
        return BloodGroupMasterMapper.toResponse(require(id));
    }

    @Transactional
    public BloodGroupMasterResponse create(BloodGroupMasterRequest request) {
        BloodGroupMaster entity = new BloodGroupMaster();
        BloodGroupMasterMapper.apply(entity, request);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return BloodGroupMasterMapper.toResponse(repository.save(entity));
    }

    @Transactional
    public BloodGroupMasterResponse update(UUID id, BloodGroupMasterRequest request) {
        BloodGroupMaster entity = require(id);
        BloodGroupMasterMapper.apply(entity, request);
        entity.setUpdatedAt(Instant.now());
        return BloodGroupMasterMapper.toResponse(repository.save(entity));
    }

    private BloodGroupMaster require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Blood group master not found"));
    }

    private static int normalizedSize(int size) {
        if (size <= 0) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(size, MAX_PAGE_SIZE);
    }
}
