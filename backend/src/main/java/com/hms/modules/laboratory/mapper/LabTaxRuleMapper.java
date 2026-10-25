package com.hms.modules.laboratory.mapper;

import org.springframework.stereotype.Component;
import com.hms.modules.laboratory.dto.response.LabTaxRuleResponse;
import com.hms.modules.laboratory.entity.LabTaxRule;

@Component
public class LabTaxRuleMapper {
    public LabTaxRuleResponse toResponse(LabTaxRule t) {
        return new LabTaxRuleResponse(t.getId(), t.getOrganizationId(), t.getRuleName(), t.getServiceCategory(),
                t.getApplicableRate(), t.getEffectiveFrom(), t.getBranchId(), t.getExemptionClassification(),
                t.getVersion(), t.getStatus(), t.getCreatedBy(), t.getCreatedAt());
    }
}
