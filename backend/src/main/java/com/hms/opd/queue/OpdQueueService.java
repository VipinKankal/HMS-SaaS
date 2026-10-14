package com.hms.opd.queue;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import com.hms.common.response.PageResponse;
import com.hms.opd.dto.response.OpdVisitResponse;
import com.hms.opd.entity.OpdVisit;
import com.hms.opd.mapper.OpdVisitMapper;
import com.hms.opd.service.OpdVisitService;
@Service
public class OpdQueueService {

    private final OpdQueueRepository repository;
    private final OpdVisitService opdVisitService;
    private final com.hms.common.security.AuthorizationService authorization;

    public OpdQueueService(OpdQueueRepository repository, OpdVisitService opdVisitService,
                          com.hms.common.security.AuthorizationService authorization) {
        this.repository = repository;
        this.opdVisitService = opdVisitService;
        this.authorization = authorization;
    }

    @Transactional(readOnly = true)
    public PageResponse<OpdVisitResponse> getQueue(UUID branchId, List<String> statuses, int page, int size) {
        authorization.requirePermission("OPD_VIEW");
        UUID currentBranch = authorization.requireBranchId();
        if (branchId != null && !branchId.equals(currentBranch)) throw new com.hms.common.exception.AuthorizationException("BRANCH_ACCESS_DENIED", "Branch access denied");
        branchId = currentBranch;
        if (statuses == null || statuses.isEmpty()) {
            statuses = List.of("REGISTERED", "WAITING");
        }
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(size <= 0 ? 20 : size, 100));
        Page<OpdVisit> results = repository.findQueue(branchId, statuses, pageable);
        return PageResponse.from(results, OpdVisitMapper::toResponse);
    }

    @Transactional
    public OpdVisitResponse call(UUID visitId) {
        return opdVisitService.updateStatus(visitId, "IN_CONSULTATION");
    }

    @Transactional
    public OpdVisitResponse start(UUID visitId) {
        return opdVisitService.updateStatus(visitId, "IN_CONSULTATION");
    }
}
