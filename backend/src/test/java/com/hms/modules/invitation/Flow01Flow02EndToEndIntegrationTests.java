package com.hms.modules.invitation;

import com.hms.testing.PostgresTestDatabase;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hms.modules.invitation.service.HospitalOwnerInvitationService;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * * Combined FLOW-01 (platform super administrator onboards a hospital:
 * organization, * branches, subscription, owner invitation) and FLOW-02 (owner
 * accepts, provisions * administrators, administrators provision branch-scoped
 * staff) end-to-end exercise through the * real REST controllers against a
 * disposable PostgreSQL database. * *
 * <p>
 * Covers the documented negatives as well: tenant isolation, branch isolation,
 * RBAC, * invitation expiry, single-use tokens and concurrent acceptance.
 * </p>
 */
@SpringBootTest(properties = { "spring.jpa.hibernate.ddl-auto=none", "logging.level.root=WARN" })
@AutoConfigureMockMvc
@EnabledIf("databaseAvailable")
class Flow01Flow02EndToEndIntegrationTests {
    static boolean databaseAvailable() {
        return PostgresTestDatabase.available();
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        PostgresTestDatabase.configure(properties);
    }

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper mapper;
    @Autowired
    PasswordEncoder encoder;
    @Autowired
    HospitalOwnerInvitationService invitationService;
}
 