package com.hms.modules.laboratory.mapper;

import org.springframework.stereotype.Component;
import com.hms.modules.laboratory.dto.response.LabDiscountResponse;
import com.hms.modules.laboratory.entity.LabDiscount;

@Component
public class LabDiscountMapper {
    public LabDiscountResponse toResponse(LabDiscount d) {
        return new LabDiscountResponse(d.getId(), d.getOrganizationId(), d.getName(), d.getKind(), d.getValue(),
                d.getEligibleType(), d.getEligibleId(), d.getBranchId(), d.getEffectiveFrom(), d.getEffectiveUntil(),
                d.getReason(), d.getStatus(), d.getCreatedBy(), d.getCreatedAt());
    }
}
