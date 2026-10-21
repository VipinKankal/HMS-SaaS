package com.hms.modules.document;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hms.common.exception.UnauthorizedException;
import com.hms.modules.document.config.DocumentProperties;
import com.hms.modules.document.service.DocumentAccessTokenService;
class DocumentAccessTokenServiceTest {

    private DocumentAccessTokenService service(long ttlSeconds) {
        DocumentProperties properties = new DocumentProperties();
        properties.setAccessSecret("a-very-secret-test-key-0123456789");
        properties.setAccessTokenTtlSeconds(ttlSeconds);
        return new DocumentAccessTokenService(properties);
    }

    @Test
    void issuedTokenRoundTripsToDocumentId() {
        UUID documentId = UUID.randomUUID();
        DocumentAccessTokenService.IssuedToken issued = service(60).issue(documentId);

        assertThat(service(60).verify(issued.token())).isEqualTo(documentId);
    }

    @Test
    void tamperedTokenIsRejected() {
        UUID documentId = UUID.randomUUID();
        String token = service(60).issue(documentId).token();
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertThatThrownBy(() -> service(60).verify(tampered))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void tokenSignedWithDifferentSecretIsRejected() {
        UUID documentId = UUID.randomUUID();
        String token = service(60).issue(documentId).token();

        DocumentProperties other = new DocumentProperties();
        other.setAccessSecret("a-completely-different-secret-key-000");
        DocumentAccessTokenService otherService = new DocumentAccessTokenService(other);

        assertThatThrownBy(() -> otherService.verify(token))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void blankTokenIsRejected() {
        assertThatThrownBy(() -> service(60).verify("  "))
                .isInstanceOf(UnauthorizedException.class);
    }
}
