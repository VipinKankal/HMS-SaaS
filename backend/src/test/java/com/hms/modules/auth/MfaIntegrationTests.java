package com.hms.modules.auth;



import com.hms.testing.PostgresTestDatabase;

import com.fasterxml.jackson.databind.ObjectMapper;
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

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hms.modules.auth.dto.request.LoginRequest;
import com.hms.modules.auth.dto.response.AuthResponse;
import com.hms.modules.auth.service.AuthService;
import com.hms.common.exception.UnauthorizedException;
/**
 * End-to-end SEC-046 coverage with the feature enabled and a configured (synthetic, test-only)
 * encryption key: enroll, confirm, enforce the login challenge, and disable.
 */
@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "logging.level.root=WARN",
        "hms.security.mfa.enabled=true",
        "hms.security.mfa.encryption-key=AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=",
        "hms.security.mfa.issuer=HMS SaaS"})
@AutoConfigureMockMvc
@EnabledIf("databaseAvailable")
class MfaIntegrationTests {
    static boolean databaseAvailable() { return PostgresTestDatabase.available(); }
    @DynamicPropertySource static void database(DynamicPropertyRegistry properties) { PostgresTestDatabase.configure(properties); }
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired PasswordEncoder encoder;
    @Autowired AuthService auth;
    private static final String PASSWORD = "Regression-only-password-42";

    @Test void enrollConfirmChallengeAndDisable() throws Exception {
        Fixture f = fixture();
        String token = auth.login(new LoginRequest(f.email(), PASSWORD)).accessToken();

        String setup = mvc.perform(post("/api/v1/auth/mfa/setup").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("data.otpauthUri").value(org.hamcrest.Matchers.startsWith("otpauth://totp/")))
                .andReturn().getResponse().getContentAsString();
        String secret = mapper.readTree(setup).path("data").path("secret").asText();
        assertThat(secret).matches("[A-Z2-7]{32}");
        assertThat(jdbc.queryForObject("SELECT enabled FROM user_mfa WHERE user_id = ?", Boolean.class, f.user())).isFalse();
        assertThat(jdbc.queryForObject("SELECT secret_encrypted FROM user_mfa WHERE user_id = ?", String.class, f.user()))
                .isNotEqualTo(secret);

        String code = totp(secret);
        mvc.perform(post("/api/v1/auth/mfa/enable").header("Authorization", "Bearer " + token)
                        .contentType("application/json").content(mapper.writeValueAsString(Map.of("code", code))))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT enabled FROM user_mfa WHERE user_id = ?", Boolean.class, f.user())).isTrue();
        assertThat(jdbc.queryForObject("SELECT confirmed_at IS NOT NULL FROM user_mfa WHERE user_id = ?", Boolean.class, f.user())).isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM login_audit_logs WHERE user_id = ? AND event_type = 'MFA_ENABLED' AND success = true",
                Integer.class, f.user())).isEqualTo(1);

        assertThatThrownBy(() -> auth.login(new LoginRequest(f.email(), PASSWORD)))
                .isInstanceOf(UnauthorizedException.class).hasMessageContaining("Multi-factor");
        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                        .content(mapper.writeValueAsString(Map.of("email", f.email(), "password", PASSWORD, "mfaCode", "000000"))))
                .andExpect(status().isUnauthorized());
        AuthResponse challenged = auth.login(new LoginRequest(f.email(), PASSWORD, f.organization(), totp(secret)));
        assertThat(challenged.accessToken()).isNotBlank();

        mvc.perform(post("/api/v1/auth/mfa/disable").header("Authorization", "Bearer " + challenged.accessToken())
                        .contentType("application/json").content(mapper.writeValueAsString(Map.of("code", totp(secret)))))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_mfa WHERE user_id = ?", Integer.class, f.user())).isZero();
        assertThat(auth.login(new LoginRequest(f.email(), PASSWORD)).accessToken()).isNotBlank();
    }

    private Fixture fixture() {
        UUID company = UUID.randomUUID(), organization = UUID.randomUUID(), branch = UUID.randomUUID();
        UUID user = UUID.randomUUID(), role = UUID.randomUUID(), permission = UUID.randomUUID();
        String email = user + "@example.test";
        jdbc.update("INSERT INTO companies (id,name,code,email,timezone,currency_code,status,created_at,updated_at) VALUES (?, 'MFA test', ?, ?, 'UTC','INR','ACTIVE',now(),now())", company, company.toString(), email);
        jdbc.update("INSERT INTO organizations (id,company_id,name,code,email,timezone,currency_code,status,created_at,updated_at) VALUES (?, ?, 'Hospital', ?, ?, 'UTC','INR','ACTIVE',now(),now())", organization, company, organization.toString(), email);
        jdbc.update("INSERT INTO branches (id,organization_id,name,code,timezone,status,created_at,updated_at) VALUES (?, ?, 'Branch', ?, 'UTC','ACTIVE',now(),now())", branch, organization, branch.toString());
        jdbc.update("INSERT INTO users (id,organization_id,first_name,last_name,email,status,created_at,updated_at) VALUES (?, ?, 'Test','User',?,'ACTIVE',now(),now())", user, organization, email);
        jdbc.update("INSERT INTO user_credentials (id,user_id,password_hash,failed_attempts,password_changed_at,must_change_password,created_at,updated_at) VALUES (?, ?, ?, 0,now(),false,now(),now())", UUID.randomUUID(), user, encoder.encode(PASSWORD));
        jdbc.update("INSERT INTO user_branches (id,user_id,organization_id,branch_id,status,assigned_at,assigned_by) VALUES (?, ?, ?, ?, 'ACTIVE',now(),?)", UUID.randomUUID(), user, organization, branch, user);
        jdbc.update("INSERT INTO roles (id,organization_id,code,name,scope_type,system_role,status,created_at,updated_at) VALUES (?, ?, 'DOCTOR','Doctor','ORGANIZATION',false,'ACTIVE',now(),now())", role, organization);
        jdbc.update("INSERT INTO permissions (id,code,name,module,action,status,created_at) VALUES (?, 'OPD_VIEW','View OPD','OPD','VIEW','ACTIVE',now()) ON CONFLICT (code) DO NOTHING", permission);
        permission = jdbc.queryForObject("SELECT id FROM permissions WHERE code='OPD_VIEW'", UUID.class);
        jdbc.update("INSERT INTO role_permissions (id,role_id,permission_id,created_at) VALUES (?, ?, ?, now())", UUID.randomUUID(), role, permission);
        jdbc.update("INSERT INTO user_roles (id,user_id,role_id,organization_id,branch_id,status,assigned_at,assigned_by) VALUES (?, ?, ?, ?, ?, 'ACTIVE',now(),?)", UUID.randomUUID(), user, role, organization, branch, user);
        return new Fixture(organization, user, email);
    }

    private static String totp(String base32Secret) throws Exception {
        byte[] key = base32Decode(base32Secret);
        long counter = System.currentTimeMillis() / 1000L / 30L;
        byte[] hash;
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec(key, "HmacSHA1"));
        hash = mac.doFinal(ByteBuffer.allocate(8).putLong(counter).array());
        int offset = hash[hash.length - 1] & 0x0F;
        int binary = ((hash[offset] & 0x7F) << 24) | ((hash[offset + 1] & 0xFF) << 16)
                | ((hash[offset + 2] & 0xFF) << 8) | (hash[offset + 3] & 0xFF);
        return String.format("%06d", binary % 1_000_000);
    }

    private static byte[] base32Decode(String encoded) {
        String normalized = encoded.trim().replace("=", "").toUpperCase(Locale.ROOT);
        String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
        int buffer = 0, bitsLeft = 0, index = 0;
        byte[] output = new byte[normalized.length() * 5 / 8];
        for (int i = 0; i < normalized.length(); i++) {
            buffer = (buffer << 5) | alphabet.indexOf(normalized.charAt(i));
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                output[index++] = (byte) ((buffer >> (bitsLeft - 8)) & 0xFF);
                bitsLeft -= 8;
            }
        }
        return output;
    }

    private record Fixture(UUID organization, UUID user, String email) { }
}