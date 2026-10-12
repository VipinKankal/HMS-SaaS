package com.hms.master;

final class ServiceMasterMapper {

    private ServiceMasterMapper() { }

    static ServiceMasterResponse toResponse(ServiceMaster entity) {
        return new ServiceMasterResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getDepartmentId(),
                entity.getCode(),
                entity.getName(),
                entity.getDescription(),
                entity.getServiceType(),
                entity.getDefaultPrice(),
                entity.getTaxApplicable(),
                entity.getTaxCode(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(ServiceMaster entity, ServiceMasterRequest request) {
        entity.setCode(request.code());
        entity.setName(request.name());
        entity.setDescription(request.description());
        entity.setServiceType(request.serviceType());
        entity.setDepartmentId(request.departmentId());
        entity.setDefaultPrice(request.defaultPrice());
        entity.setTaxApplicable(request.taxApplicable());
        entity.setTaxCode(request.taxCode());
        entity.setStatus(request.status());
    }
}
