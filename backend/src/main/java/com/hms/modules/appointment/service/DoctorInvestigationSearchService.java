package com.hms.modules.appointment.service;

import com.hms.modules.clinical.dto.response.InvestigationCatalogItemResponse;
import com.hms.modules.clinical.dto.response.InvestigationSearchResponse;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class DoctorInvestigationSearchService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final String FILTERED_CATALOG_SQL = """
            select id, name, modality, source, code
            from (
                select id, name, 'LAB' as modality, 'IN_HOUSE' as source, code
                from lab_test_masters
                where organization_id = ? and (branch_id = ? or branch_id is null)
                  and status = 'ACTIVE' and deleted_at is null
                  and (? = '' or lower(name) like ? or lower(code) like ?)
                union all
                select id, name, 'RADIOLOGY' as modality, 'IN_HOUSE' as source, code
                from radiology_procedures
                where organization_id = ? and (branch_id = ? or branch_id is null)
                  and status = 'ACTIVE' and deleted_at is null
                  and (? = '' or lower(name) like ? or lower(code) like ?)
            ) catalog_items
            where (? = 'ALL' or modality = ?)
            """;
    private static final String COUNT_SQL =
            "select count(*) from (" + FILTERED_CATALOG_SQL + ") filtered_catalog";
    private static final String ITEMS_SQL =
            FILTERED_CATALOG_SQL + " order by lower(name), code limit ? offset ?";

    private final AuthorizationService authorization;
    private final JdbcTemplate jdbc;

    public DoctorInvestigationSearchService(AuthorizationService authorization, JdbcTemplate jdbc) {
        this.authorization = authorization;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public InvestigationSearchResponse search(String query, String modality, int page, int size) {
        authorization.requireRole("DOCTOR");
        authorization.requirePermission("APPOINTMENT_VIEW");
        String term = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (term.length() > 100) {
            throw new com.hms.common.exception.BusinessValidationException(
                    "INVESTIGATION_SEARCH_TOO_LONG", "Investigation search is too long");
        }
        if (page < 1) {
            throw new com.hms.common.exception.BusinessValidationException(
                    "INVESTIGATION_PAGE_INVALID", "Investigation search page must be at least 1");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new com.hms.common.exception.BusinessValidationException(
                    "INVESTIGATION_PAGE_SIZE_INVALID",
                    "Investigation page size must be between 1 and " + MAX_PAGE_SIZE);
        }
        String modalityFilter = modality == null || modality.isBlank()
                ? "ALL" : modality.trim().toUpperCase(Locale.ROOT);
        if (!List.of("ALL", "LAB", "RADIOLOGY").contains(modalityFilter)) {
            throw new com.hms.common.exception.BusinessValidationException(
                    "INVESTIGATION_MODALITY_INVALID", "Investigation modality must be ALL, LAB, or RADIOLOGY");
        }
        String pattern = "%" + term + "%";
        Object[] filters = {
                authorization.requireOrganizationId(), authorization.requireBranchId(),
                term, pattern, pattern,
                authorization.requireOrganizationId(), authorization.requireBranchId(),
                term, pattern, pattern,
                modalityFilter, modalityFilter
        };
        long offsetValue = ((long) page - 1) * size;
        if (offsetValue > Integer.MAX_VALUE) {
            throw new com.hms.common.exception.BusinessValidationException(
                    "INVESTIGATION_PAGE_INVALID", "Investigation search page is too large");
        }
        int offset = (int) offsetValue;
        long totalCount = jdbc.queryForObject(COUNT_SQL, Long.class, filters);
        List<InvestigationCatalogItemResponse> items = jdbc.query(ITEMS_SQL,
                (result, row) -> new InvestigationCatalogItemResponse(
                result.getObject("id", java.util.UUID.class),
                result.getString("name"),
                result.getString("modality"),
                result.getString("source"),
                result.getString("code")),
                appendPagination(filters, size, offset));
        return new InvestigationSearchResponse(
                items, items.size(), totalCount, (long) offset + items.size() < totalCount);
    }

    private Object[] appendPagination(Object[] filters, int pageSize, int offset) {
        Object[] parameters = java.util.Arrays.copyOf(filters, filters.length + 2);
        parameters[filters.length] = pageSize;
        parameters[filters.length + 1] = offset;
        return parameters;
    }
}
