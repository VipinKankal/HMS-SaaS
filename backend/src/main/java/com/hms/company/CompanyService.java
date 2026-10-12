package com.hms.company;

import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

@Service
public class CompanyService {

    private static final String NOT_FOUND_CODE = "COMPANY_NOT_FOUND";
    private static final String DUPLICATE_CODE = "COMPANY_CODE_ALREADY_EXISTS";

    private final CompanyRepository repository;
    private final com.hms.common.security.PlatformAccessService access;

    public CompanyService(CompanyRepository repository, com.hms.common.security.PlatformAccessService access) {
        this.repository = repository;
        this.access=access;
    }

    @Transactional(readOnly = true)
    public PageResponse<CompanyResponse> list(String status, int page, int size) {
        access.requireAdministrator();
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        UUID company=access.currentCompanyOrAll();
        if (company != null) {
            Company own=require(company);
            java.util.List<Company> matches=status==null || status.equals(own.getStatus()) ? java.util.List.of(own) : java.util.List.of();
            return PageResponse.from(new org.springframework.data.domain.PageImpl<>(pageable.getPageNumber()==0 ? matches : java.util.List.of(),pageable,matches.size()),CompanyMapper::toResponse);
        }
        Page<Company> results = status == null || status.isBlank()
                ? repository.findAll(pageable)
                : repository.findByStatus(status, pageable);
        return PageResponse.from(results, CompanyMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public CompanyResponse get(UUID id) {
        return CompanyMapper.toResponse(require(id));
    }

    @Transactional
    public CompanyResponse create(CompanyRequest request) {
        access.requireSuperAdministrator();
        if (repository.existsByCode(request.code())) {
            throw new ConflictException(DUPLICATE_CODE, "Company code already exists");
        }
        Company entity = new Company();
        CompanyMapper.apply(entity, request);
        return CompanyMapper.toResponse(repository.save(entity));
    }

    @Transactional
    public CompanyResponse update(UUID id, CompanyRequest request) {
        Company entity = require(id);
        if (!Objects.equals(entity.getCode(), request.code()) && repository.existsByCode(request.code())) {
            throw new ConflictException(DUPLICATE_CODE, "Company code already exists");
        }
        CompanyMapper.apply(entity, request);
        return CompanyMapper.toResponse(repository.save(entity));
    }

    private Company require(UUID id) {
        access.requireCompany(id);
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Company not found"));
    }
}
