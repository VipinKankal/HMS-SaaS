package com.hms.modules.pricing;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.pricing.dto.request.ServicePriceVersionCreateRequest;
import com.hms.modules.pricing.dto.response.PricingCatalogResponse;
import com.hms.modules.pricing.repository.ServicePriceVersionRepository;
import com.hms.modules.pricing.service.OwnerPricingImpactService;
import com.hms.modules.pricing.service.OwnerPricingService;
import com.hms.modules.laboratory.repository.LabTestMasterRepository;
import com.hms.modules.radiology.repository.RadiologyProcedureRepository;
import com.hms.modules.doctor.repository.DoctorFeeRepository;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.staff.repository.StaffInvitationRepository;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.appointment.repository.AppointmentTypeRepository;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OwnerRadiologyPricingReadinessTest {
    @Mock AuthorizationService authorization;
    @Mock AuditService audit;
    @Mock ServicePriceVersionRepository versions;
    @Mock LabTestMasterRepository labs;
    @Mock RadiologyProcedureRepository radiology;
    @Mock DoctorProfileRepository doctors;
    @Mock DoctorFeeRepository doctorFees;
    @Mock UserRepository users;
    @Mock StaffInvitationRepository invitations;
    @Mock BranchRepository branches;
    @Mock OrganizationRepository organizations;
    @Mock AppointmentTypeRepository appointmentTypes;
    @Mock OwnerPricingImpactService impact;
    @InjectMocks OwnerPricingService service;

    @Test
    void unpricedImagingProcedureIsReportedAsPricingRequired() {
        UUID organizationId = UUID.randomUUID();
        UUID procedureId = UUID.randomUUID();
        var procedure = new com.hms.modules.radiology.entity.RadiologyProcedure();
        procedure.setId(procedureId);
        procedure.setOrganizationId(organizationId);
        procedure.setCode("XR-01");
        procedure.setName("Chest X-Ray");
        procedure.setStatus("ACTIVE");
        procedure.setPrice(BigDecimal.ZERO);
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(versions.findVersions(eq(organizationId), eq("RADIOLOGY_PROCEDURE"), isNull(), isNull(), anyString())).thenReturn(List.of());
        when(radiology.listForOwner(organizationId, null, null)).thenReturn(List.of(procedure));
        when(organizations.findById(organizationId)).thenReturn(java.util.Optional.empty());

        PricingCatalogResponse response = service.getCatalog("RADIOLOGY_PROCEDURE", null, null);

        assertThat(response.items()).singleElement()
                .extracting(PricingCatalogResponse.CatalogItem::pricingStatus)
                .isEqualTo("PRICING_REQUIRED");
        assertThat(response.items().get(0).upcomingPrice()).isNull();
    }
}
