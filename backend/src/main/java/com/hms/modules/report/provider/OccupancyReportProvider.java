package com.hms.modules.report.provider;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.hms.modules.ipd.repository.BedRepository;
import com.hms.modules.ipd.repository.RoomRepository;
import com.hms.modules.ipd.repository.WardRepository;
import com.hms.modules.report.dto.request.ReportFilters;
import com.hms.modules.report.service.ReportDataProvider;
/**
 * Organization/branch-scoped occupancy report. Aggregates bed/ward/room data.
 */
@Component
public class OccupancyReportProvider implements ReportDataProvider {

    private final BedRepository bedRepository;

    public OccupancyReportProvider(BedRepository bedRepository,
                                   WardRepository wardRepository,
                                   RoomRepository roomRepository) {
        this.bedRepository = bedRepository;
    }

    @Override
    public Page<Map<String, Object>> search(UUID organizationId,
                                            UUID branchId,
                                            Map<String, String> filters,
                                            Pageable pageable) {
        // Primary data source is beds, with ward/room context
        String status = ReportFilters.text(filters, "status");
        UUID wardId = ReportFilters.uuid(filters, "wardId");
        UUID roomId = ReportFilters.uuid(filters, "roomId");

        return bedRepository.searchByOrgAndBranch(
                organizationId,
                branchId,
                wardId,
                roomId,
                status,
                pageable).map(bed -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("bedId", bed.getId().toString());
                    row.put("bedNumber", bed.getBedNumber());
                    row.put("bedType", bed.getBedType());
                    row.put("status", bed.getStatus());
                    row.put("wardId", bed.getWardId() == null ? null : bed.getWardId().toString());
                    row.put("roomId", bed.getRoomId() == null ? null : bed.getRoomId().toString());
                    row.put("organizationId", bed.getOrganizationId() == null ? null : bed.getOrganizationId().toString());
                    row.put("branchId", bed.getBranchId() == null ? null : bed.getBranchId().toString());
                    return row;
                });
    }
}