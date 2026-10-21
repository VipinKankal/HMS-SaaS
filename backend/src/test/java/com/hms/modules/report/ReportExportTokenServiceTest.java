package com.hms.modules.report;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hms.common.exception.UnauthorizedException;
import com.hms.modules.report.config.ReportProperties;
import com.hms.modules.report.service.ReportExportTokenService;
class ReportExportTokenServiceTest {

    private ReportExportTokenService service(long ttlSeconds, String secret) {
        ReportProperties properties = new ReportProperties();
        properties.setAccessSecret(secret);
        properties.setAccessTokenTtlSeconds(ttlSeconds);
        return new ReportExportTokenService(properties);
    }

    @Test
    void issuedTokenRoundTripsToExportId() {
        UUID exportId = UUID.randomUUID();
        ReportExportTokenService.IssuedToken issued = service(60, "report-secret-key-0123456789").issue(exportId);

        assertThat(service(60, "report-secret-key-0123456789").verify(issued.token())).isEqualTo(exportId);
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = service(60, "report-secret-key-0123456789").issue(UUID.randomUUID()).token();
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertThatThrownBy(() -> service(60, "report-secret-key-0123456789").verify(tampered))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void tokenSignedWithDifferentSecretIsRejected() {
        String token = service(60, "report-secret-key-0123456789").issue(UUID.randomUUID()).token();

        assertThatThrownBy(() -> service(60, "another-report-secret-key-000000").verify(token))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void blankTokenIsRejected() {
        assertThatThrownBy(() -> service(60, "report-secret-key-0123456789").verify("  "))
                .isInstanceOf(UnauthorizedException.class);
    }
}
