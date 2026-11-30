package com.hms.modules.ipdpackage.service;

import com.hms.common.response.PageResponse;
import com.hms.modules.ipdpackage.dto.IpdPackageCategoryRequest;
import com.hms.modules.ipdpackage.dto.IpdPackageCategoryResponse;
import com.hms.modules.ipdpackage.dto.IpdPackageCategoryStatusRequest;
import java.util.UUID;

public interface IpdPackageCategoryService {
    PageResponse<IpdPackageCategoryResponse> list(String status, int page, int size);
    IpdPackageCategoryResponse get(UUID id);
    IpdPackageCategoryResponse create(IpdPackageCategoryRequest request);
    IpdPackageCategoryResponse update(UUID id, IpdPackageCategoryRequest request);
    IpdPackageCategoryResponse changeStatus(UUID id, IpdPackageCategoryStatusRequest request);
    IpdPackageCategoryResponse delete(UUID id, String reason);
    void hardDelete(UUID id);
}
