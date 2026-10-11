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
public class GenderMasterService {

    private static final String NOT_FOUND_CODE = "GENDER_MASTER_NOT_FOUND";
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final GenderMasterRepository repository;

    public GenderMasterService(GenderMasterRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public PageResponse<GenderMasterResponse> list(String status, int page, int size) {
        PageRequest pageRequest = PageRequest.of(
                Math.max(page, 0),
                normalizedSize(size),
                Sort.by(Sort.Direction.ASC, "name"));
        Page<GenderMaster> results = status == null || status.isBlank()
                ? repository.findAll(pageRequest)
                : repository.findByStatus(status, pageRequest);
        return PageResponse.from(results, GenderMasterMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public GenderMasterResponse get(UUID id) {
        return GenderMasterMapper.toResponse(require(id));
    }

    @Transactional
    public GenderMasterResponse create(GenderMasterRequest request) {
        GenderMaster entity = new GenderMaster();
        GenderMasterMapper.apply(entity, request);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return GenderMasterMapper.toResponse(repository.save(entity));
    }

    @Transactional
    public GenderMasterResponse update(UUID id, GenderMasterRequest request) {
        GenderMaster entity = require(id);
        GenderMasterMapper.apply(entity, request);
        entity.setUpdatedAt(Instant.now());
        return GenderMasterMapper.toResponse(repository.save(entity));
    }

    private GenderMaster require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Gender master not found"));
    }

    private static int normalizedSize(int size) {
        if (size <= 0) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(size, MAX_PAGE_SIZE);
    }
}
