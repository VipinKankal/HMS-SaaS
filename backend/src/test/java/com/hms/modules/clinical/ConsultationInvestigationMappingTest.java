package com.hms.modules.clinical;

import com.hms.modules.clinical.dto.request.ConsultationRequest;
import com.hms.modules.clinical.dto.request.InvestigationItemRequest;
import com.hms.modules.clinical.entity.Consultation;
import com.hms.modules.clinical.mapper.ConsultationMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ConsultationInvestigationMappingTest {

    @Test
    void mapsInHouseExternalAndCustomCatalogRequestsWithoutCatalogFks() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID labCatalogId = UUID.randomUUID();
        UUID radiologyCatalogId = UUID.randomUUID();
        ConsultationRequest request = new ConsultationRequest(
                UUID.randomUUID(), null, null, null, null, null, "DRAFT", List.of(
                new InvestigationItemRequest("CBC", "LAB", "IN_HOUSE", labCatalogId, null, true),
                new InvestigationItemRequest("Outside CBC", "LAB", "EXTERNAL", null, "Urgent", true),
                new InvestigationItemRequest("Custom X-ray", "RADIOLOGY", "CUSTOM", null, null, true),
                new InvestigationItemRequest("In-house X-ray", "RADIOLOGY", "IN_HOUSE",
                        radiologyCatalogId, null, false)));
        Consultation consultation = new Consultation();

        ConsultationMapper.apply(consultation, request, organizationId, branchId);

        var response = ConsultationMapper.toResponse(consultation);
        assertThat(response.investigations()).hasSize(4);
        assertThat(response.investigations())
                .extracting(item -> item.source())
                .containsExactly("IN_HOUSE", "EXTERNAL", "CUSTOM", "IN_HOUSE");
        assertThat(response.investigations())
                .extracting(item -> item.catalogRequested())
                .containsExactly(true, true, true, false);
        assertThat(response.investigations())
                .extracting(item -> item.catalogRequestStatus())
                .containsExactly("PENDING", "PENDING", "PENDING", "NONE");
        assertThat(consultation.getInvestigations())
                .allSatisfy(item -> {
                    assertThat(item.getOrganizationId()).isEqualTo(organizationId);
                    assertThat(item.getBranchId()).isEqualTo(branchId);
                    assertThat(item.getConsultation()).isSameAs(consultation);
                });
    }
}
