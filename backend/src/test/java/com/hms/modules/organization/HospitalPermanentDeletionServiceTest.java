package com.hms.modules.organization;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.jdbc.core.JdbcTemplate;

import com.hms.modules.branch.repository.BranchRepository;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.organization.service.HospitalPermanentDeletionService;
import com.hms.security.TenantAdministrationAccessService;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HospitalPermanentDeletionServiceTest {
    @Test
    void removesHospitalUrlBeforeOrganization() {
        UUID id = UUID.randomUUID();
        Organization organization = new Organization();
        organization.setName("Acme Hospital");
        OrganizationRepository organizations = mock(OrganizationRepository.class);
        BranchRepository branches = mock(BranchRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(organizations.findById(id)).thenReturn(Optional.of(organization));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(id))).thenReturn(0);
        when(branches.findByOrganizationIdAndStatusOrderByNameAsc(id, "ACTIVE")).thenReturn(List.of());
        when(branches.findByOrganizationIdAndStatusOrderByNameAsc(id, "INACTIVE")).thenReturn(List.of());

        new HospitalPermanentDeletionService(organizations, branches,
                mock(TenantAdministrationAccessService.class), jdbc).delete(id, "Acme Hospital");

        InOrder order = inOrder(jdbc, organizations);
        order.verify(jdbc).update("delete from hospital_urls where organization_id = ?", id);
        order.verify(organizations).delete(organization);
    }
}
