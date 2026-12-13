package com.hms.modules.auth.service;

import com.hms.common.exception.UnauthorizedException;
import com.hms.modules.hospitalurl.entity.HospitalUrl;
import com.hms.modules.hospitalurl.repository.HospitalUrlRepository;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import java.util.UUID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class TenantHostResolverTest {
    private OrganizationRepository organizations;
    private HospitalUrlRepository hospitalUrls;
    private TenantHostResolver resolver;
    private UUID organizationId;

    @BeforeEach
    void setUp() {
        organizations = mock(OrganizationRepository.class);
        hospitalUrls = mock(HospitalUrlRepository.class);
        resolver = new TenantHostResolver(organizations, hospitalUrls, "hms.com", "admin,api,www");
        organizationId = UUID.randomUUID();
    }

    @Test void exactApexIsPlatformAndExternalHostIsUnknown() {
        assertThat(resolver.classify("hms.com").type()).isEqualTo(TenantHostResolver.HostType.PLATFORM);
        assertThat(resolver.classify("evil.example").type()).isEqualTo(TenantHostResolver.HostType.UNKNOWN);
    }

    @Test void activeOneLabelTenantResolvesCaseInsensitivelyAndWithValidPort() {
        stubActive("citycare");
        assertThat(resolver.classify("CiTyCaRe.HMS.COM:5173").organizationId()).isEqualTo(organizationId);
        assertThat(resolver.organizationFor("citycare.hms.com")).isEqualTo(organizationId);
    }

    @Test void rejectsNestedMalformedAndInvalidPortHosts() {
        assertThat(resolver.classify("branch.citycare.hms.com").type()).isEqualTo(TenantHostResolver.HostType.UNKNOWN);
        assertThat(resolver.classify("-bad.hms.com").type()).isEqualTo(TenantHostResolver.HostType.UNKNOWN);
        assertThat(resolver.classify("citycare.hms.com:70000").type()).isEqualTo(TenantHostResolver.HostType.UNKNOWN);
        assertThat(resolver.classify("citycare.hms.com,attacker.test").type()).isEqualTo(TenantHostResolver.HostType.UNKNOWN);
    }

    @Test void reservedLabelsAreConsistentlyRejected() {
        assertThat(resolver.classify("api.hms.com").type()).isEqualTo(TenantHostResolver.HostType.RESERVED);
        assertThat(resolver.classify("www.hms.com").type()).isEqualTo(TenantHostResolver.HostType.RESERVED);
        assertThat(resolver.classify("admin.hms.com").type()).isEqualTo(TenantHostResolver.HostType.RESERVED);
        assertThatThrownBy(() -> resolver.requireKnownOrganizationForLogin("api.hms.com"))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test void unknownReservedLockedAndInactiveUrlsDoNotResolve() {
        when(hospitalUrls.findByUrlSlug("missing")).thenReturn(Optional.empty());
        assertThat(resolver.classify("missing.hms.com").type()).isEqualTo(TenantHostResolver.HostType.UNKNOWN);
        assertUrlStatusIsUnknown("reserved", HospitalUrl.STATUS_RESERVED);
        assertUrlStatusIsUnknown("locked", HospitalUrl.STATUS_LOCKED);

        HospitalUrl active = url("inactive", HospitalUrl.STATUS_ACTIVE);
        when(hospitalUrls.findByUrlSlug("inactive")).thenReturn(Optional.of(active));
        Organization inactiveOrganization = organization("inactive", "SUSPENDED");
        when(organizations.findById(organizationId)).thenReturn(Optional.of(inactiveOrganization));
        assertThat(resolver.classify("inactive.hms.com").type()).isEqualTo(TenantHostResolver.HostType.UNKNOWN);
    }

    @Test void urlAndOrganizationSlugsMustMatch() {
        when(hospitalUrls.findByUrlSlug("citycare")).thenReturn(Optional.of(url("citycare", HospitalUrl.STATUS_ACTIVE)));
        when(organizations.findById(organizationId)).thenReturn(Optional.of(organization("another", "ACTIVE")));
        assertThat(resolver.classify("citycare.hms.com").type()).isEqualTo(TenantHostResolver.HostType.UNKNOWN);
    }

    @Test void localConfiguredApexAndTenantAreRecognized() {
        TenantHostResolver local = new TenantHostResolver(organizations, hospitalUrls, "localhost", "admin,api,www");
        stubActive("gajanan-hospital");
        assertThat(local.classify("localhost:5173").type()).isEqualTo(TenantHostResolver.HostType.PLATFORM);
        assertThat(local.classify("127.0.0.1:8080").type()).isEqualTo(TenantHostResolver.HostType.PLATFORM);
        assertThat(local.classify("gajanan-hospital.localhost:5173"))
                .isEqualTo(new TenantHostResolver.HostResolution(
                        TenantHostResolver.HostType.TENANT, "gajanan-hospital.localhost", organizationId));
        assertThat(local.classify("inactive.localhost:5173").type())
                .isEqualTo(TenantHostResolver.HostType.UNKNOWN);
        assertThatThrownBy(() -> local.requireKnownOrganizationForLogin("inactive.localhost:5173"))
                .isInstanceOf(UnauthorizedException.class);
    }

    private void assertUrlStatusIsUnknown(String slug, String status) {
        when(hospitalUrls.findByUrlSlug(slug)).thenReturn(Optional.of(url(slug, status)));
        assertThat(resolver.classify(slug + ".hms.com").type()).isEqualTo(TenantHostResolver.HostType.UNKNOWN);
    }

    private void stubActive(String slug) {
        when(hospitalUrls.findByUrlSlug(slug)).thenReturn(Optional.of(url(slug, HospitalUrl.STATUS_ACTIVE)));
        when(organizations.findById(organizationId)).thenReturn(Optional.of(organization(slug, "ACTIVE")));
    }

    private HospitalUrl url(String slug, String status) {
        HospitalUrl url = new HospitalUrl();
        url.setOrganizationId(organizationId);
        url.setUrlSlug(slug);
        url.setStatus(status);
        return url;
    }

    private Organization organization(String slug, String status) {
        Organization organization = new Organization();
        try {
            var id = com.hms.common.persistence.ApplicationAssignedUuidAuditEntity.class.getDeclaredField("id");
            id.setAccessible(true);
            id.set(organization, organizationId);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
        organization.setSlug(slug);
        organization.setStatus(status);
        organization.setName("Test Hospital");
        return organization;
    }
}
