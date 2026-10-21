package com.hms.modules.patientportal;


import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.hms.common.exception.UnauthorizedException;
import com.hms.modules.patientportal.dto.request.PatientPortalLoginRequest;
import com.hms.modules.patientportal.entity.PortalSession;
import com.hms.modules.patientportal.service.PatientPortalAuthService;
import com.hms.modules.patientportal.service.PortalResourceService;
import com.hms.testing.PostgresTestDatabase;
@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=validate", "logging.level.root=WARN"})
@AutoConfigureMockMvc
@EnabledIf("databaseAvailable")
class PortalSecurityIntegrationTests {
    static boolean databaseAvailable() { return PostgresTestDatabase.available(); }
    @DynamicPropertySource static void database(DynamicPropertyRegistry properties) { PostgresTestDatabase.configure(properties); }
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired PatientPortalAuthService auth;
    @Autowired PortalResourceService resources;
    @Autowired MockMvc mvc;

    @Test void failedLoginCounterCommitsAndLocksAfterRepeatedFailures() {
        Fixture f = fixture();
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> auth.login(new PatientPortalLoginRequest(f.email(), "incorrect")))
                    .isInstanceOf(UnauthorizedException.class);
        }
        assertThat(jdbc.queryForObject("select failed_attempts from patient_portal_credentials where portal_account_id = ?",
                Integer.class, f.account())).isEqualTo(5);
        assertThatThrownBy(() -> auth.login(new PatientPortalLoginRequest(f.email(), "Portal-password-42")))
                .isInstanceOf(UnauthorizedException.class).hasMessageContaining("locked");
    }

    @Test void opaqueSessionWorksThroughSecurityChainAndLogoutRevokesIt() throws Exception {
        Fixture f = fixture();
        String token = auth.login(new PatientPortalLoginRequest(f.email(), "Portal-password-42")).token();
        mvc.perform(get("/api/v1/portal/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("data.patientId").value(f.patient().toString()));
        for (String path : java.util.List.of("lab-reports", "radiology-reports", "dicom", "discharges", "payments", "receipts", "notifications")) {
            mvc.perform(get("/api/v1/portal/" + path).header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk()).andExpect(jsonPath("data.content").isArray());
        }
        auth.logout("Bearer " + token);
        mvc.perform(get("/api/v1/portal/payments").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test void notificationReadsFilterBothPatientAndOrganizationAndClampPagination() {
        Fixture own = fixture(), other = fixture();
        jdbc.update("insert into notifications(id, organization_id, patient_id, channel, title, status, created_at) values (?, ?, ?, 'IN_APP','Mine','SENT',now())",
                UUID.randomUUID(), own.organization(), own.patient());
        jdbc.update("insert into notifications(id, organization_id, patient_id, channel, title, status, created_at) values (?, ?, ?, 'IN_APP','Other','SENT',now())",
                UUID.randomUUID(), other.organization(), other.patient());
        var page = resources.list(new PortalSession("opaque", own.account(), own.patient(), own.organization()),
                PortalResourceService.Resource.NOTIFICATIONS, 0, 10000);
        assertThat(page.size()).isEqualTo(100);
        assertThat(page.content()).hasSize(1);
        assertThat(page.content().getFirst().get("title")).isEqualTo("Mine");
        assertThat(resources.list(new PortalSession("opaque", own.account(), own.patient(), other.organization()),
                PortalResourceService.Resource.NOTIFICATIONS, 0, 20).content()).isEmpty();
    }

    private Fixture fixture() {
        UUID company = UUID.randomUUID(), organization = UUID.randomUUID(), patient = UUID.randomUUID(), account = UUID.randomUUID();
        String email = account + "@example.test";
        jdbc.update("insert into companies(id,name,code,email,timezone,currency_code,status,created_at,updated_at) values (?, 'Portal test', ?, ?, 'UTC','INR','ACTIVE',now(),now())", company, company.toString(), email);
        jdbc.update("insert into organizations(id,company_id,name,code,email,timezone,currency_code,status,created_at,updated_at) values (?, ?, 'Portal hospital', ?, ?, 'UTC','INR','ACTIVE',now(),now())", organization, company, organization.toString(), email);
        jdbc.update("insert into patients(id,organization_id,uhid,first_name,last_name,status,created_at,updated_at) values (?, ?, ?, 'Portal', 'Patient', 'ACTIVE',now(),now())", patient, organization, patient.toString());
        jdbc.update("insert into patient_portal_accounts(id,patient_id,organization_id,email,status) values (?, ?, ?, ?, 'ACTIVE')", account, patient, organization, email);
        jdbc.update("insert into patient_portal_credentials(id,portal_account_id,password_hash,failed_attempts) values (?, ?, ?, 0)", UUID.randomUUID(), account, encoder.encode("Portal-password-42"));
        return new Fixture(organization, patient, account, email);
    }
    record Fixture(UUID organization, UUID patient, UUID account, String email) { }
}
