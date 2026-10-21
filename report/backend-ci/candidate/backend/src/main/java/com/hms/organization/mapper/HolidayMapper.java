package com.hms.modules.organization.mapper;

import com.hms.modules.organization.dto.request.HolidayRequest;
import com.hms.modules.organization.dto.response.HolidayResponse;
import com.hms.modules.organization.entity.Holiday;
public final class HolidayMapper {

    private HolidayMapper() { }

    public static HolidayResponse toResponse(Holiday entity) {
        return new HolidayResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getHolidayDate(),
                entity.getName(),
                entity.getDescription(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(Holiday entity, HolidayRequest request) {
        entity.setOrganizationId(request.organizationId());
        entity.setBranchId(request.branchId());
        entity.setHolidayDate(request.holidayDate());
        entity.setName(request.name());
        entity.setDescription(request.description());
        entity.setStatus(request.status());
    }
}
