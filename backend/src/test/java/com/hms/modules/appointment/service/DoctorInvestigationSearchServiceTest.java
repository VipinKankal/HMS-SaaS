package com.hms.modules.appointment.service;

import com.hms.modules.clinical.dto.response.InvestigationCatalogItemResponse;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DoctorInvestigationSearchServiceTest {

    @Mock private AuthorizationService authorization;
    @Mock private JdbcTemplate jdbc;

    private final UUID organizationId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();
    private DoctorInvestigationSearchService service;

    @BeforeEach
    void setUp() {
        service = new DoctorInvestigationSearchService(authorization, jdbc);
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(authorization.requireBranchId()).thenReturn(branchId);
    }

    @Test
    void blankSearchReturnsFiveItemsAndScopedTotalCount() {
        List<InvestigationCatalogItemResponse> items = IntStream.range(0, 5)
                .mapToObj(index -> new InvestigationCatalogItemResponse(
                        UUID.randomUUID(), "Test " + index, "LAB", "IN_HOUSE", "T" + index))
                .toList();
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(15L);
        when(jdbc.query(anyString(), org.mockito.ArgumentMatchers
                .<RowMapper<InvestigationCatalogItemResponse>>any(), any(Object[].class)))
                .thenReturn(items);

        var response = service.search(null, null, 1, 5);

        assertThat(response.items()).hasSize(5);
        assertThat(response.returnedCount()).isEqualTo(5);
        assertThat(response.totalCount()).isEqualTo(15);
        assertThat(response.hasMore()).isTrue();
        assertThat(response.items()).allSatisfy(item -> assertThat(item.source()).isEqualTo("IN_HOUSE"));

        ArgumentCaptor<String> countSql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> countParameters = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).queryForObject(countSql.capture(), eq(Long.class), countParameters.capture());
        assertThat(countSql.getValue()).contains("lab_test_masters", "radiology_procedures")
                .contains("status = 'ACTIVE'", "organization_id = ?", "branch_id = ?",
                        "deleted_at is null")
                .doesNotContain("price");
        assertThat(countParameters.getValue()).contains(organizationId, branchId, "", "ALL");
        ArgumentCaptor<Object[]> itemParameters = ArgumentCaptor.forClass(Object[].class);
        ArgumentCaptor<String> itemSql = ArgumentCaptor.forClass(String.class);
        verify(jdbc).query(itemSql.capture(), org.mockito.ArgumentMatchers
                .<RowMapper<InvestigationCatalogItemResponse>>any(), itemParameters.capture());
        assertThat(itemSql.getValue()).contains("deleted_at is null", "limit ? offset ?")
                .doesNotContain("price");
        assertThat(itemParameters.getValue()).contains(5, 0);
    }

    @Test
    void searchTermAndModalityFilterAreAppliedBeforeCountAndPagination() {
        var item = new InvestigationCatalogItemResponse(
                UUID.randomUUID(), "Knee X-ray", "RADIOLOGY", "IN_HOUSE", "XR-KNEE");
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(8L);
        when(jdbc.query(anyString(), org.mockito.ArgumentMatchers
                .<RowMapper<InvestigationCatalogItemResponse>>any(), any(Object[].class)))
                .thenReturn(List.of(item));

        var response = service.search(" Knee ", "radiology", 2, 5);

        assertThat(response.items()).containsExactly(item);
        assertThat(response.returnedCount()).isEqualTo(1);
        assertThat(response.totalCount()).isEqualTo(8);
        assertThat(response.hasMore()).isTrue();
        ArgumentCaptor<Object[]> parameters = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).queryForObject(anyString(), eq(Long.class), parameters.capture());
        assertThat(parameters.getValue()).contains("knee", "%knee%", "RADIOLOGY");
        ArgumentCaptor<Object[]> itemParameters = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).query(anyString(), org.mockito.ArgumentMatchers
                .<RowMapper<InvestigationCatalogItemResponse>>any(), itemParameters.capture());
        assertThat(itemParameters.getValue()).contains(5, 5);
    }
}
