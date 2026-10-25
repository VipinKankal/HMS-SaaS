package com.hms.modules.laboratory.mapper;

import org.springframework.stereotype.Component;
import com.hms.modules.laboratory.dto.response.LabPackagePriceResponse;
import com.hms.modules.laboratory.entity.LabPackagePrice;
import java.sql.ResultSet;
import java.sql.SQLException;

@Component
public class LabPackagePriceMapper {

    public LabPackagePriceResponse toResponse(LabPackagePrice price) {
        return new LabPackagePriceResponse(
                price.getId(), price.getPackageId(), null, price.getBranchId(),
                price.getPackagePrice(), price.getMrp(), price.getHospitalSellingPrice(),
                price.getEffectiveFrom(), price.getReason(), price.getStatus(),
                price.getVersionNumber(), price.getCreatedBy(), price.getCreatedAt());
    }

    public LabPackagePriceResponse toResponse(ResultSet rs) throws SQLException {
        return new LabPackagePriceResponse(
                rs.getObject("id", java.util.UUID.class),
                rs.getObject("package_id", java.util.UUID.class),
                rs.getObject("composition_version", Integer.class) != null ? rs.getInt("composition_version") : null,
                rs.getObject("branch_id", java.util.UUID.class),
                rs.getBigDecimal("package_price"),
                rs.getBigDecimal("mrp"),
                rs.getBigDecimal("hospital_selling_price"),
                rs.getTimestamp("effective_from") == null ? null : rs.getTimestamp("effective_from").toInstant(),
                rs.getString("reason"),
                rs.getString("status"),
                rs.getObject("version_number", Integer.class),
                rs.getObject("created_by", java.util.UUID.class),
                rs.getTimestamp("created_at") == null ? null : rs.getTimestamp("created_at").toInstant());
    }
}
