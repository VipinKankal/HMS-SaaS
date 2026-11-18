package com.hms.modules.master.mapper;

import com.hms.modules.master.dto.request.ServiceMasterRequest;
import com.hms.modules.master.dto.response.ServiceMasterResponse;
import com.hms.modules.master.entity.ServiceMaster;
public final class ServiceMasterMapper {

    private ServiceMasterMapper() { }

    public static ServiceMasterResponse toResponse(ServiceMaster entity) {
        return new ServiceMasterResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getDepartmentId(),
                entity.getCode(),
                entity.getName(),
                entity.getDescription(),
                entity.getServiceType(),
                entity.getServiceCategory(),
                entity.getDefaultPrice(),
                entity.getTaxApplicable(),
                entity.getTaxCode(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(ServiceMaster entity, ServiceMasterRequest request) {
        entity.setName(request.name());
        entity.setDescription(request.description());
        entity.setServiceType(request.serviceType());
        entity.setServiceCategory(request.serviceCategory());
        entity.setDepartmentId(request.departmentId());
        entity.setDefaultPrice(request.defaultPrice());
        entity.setTaxApplicable(request.taxApplicable());
        entity.setTaxCode(request.taxCode());
        entity.setStatus(request.status());
    }
}
