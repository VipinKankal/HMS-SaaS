package com.hms.common.security;

import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
public class JwtAccessTokenService {

    public static final Duration ACCESS_TOKEN_LIFETIME = Duration.ofMinutes(15);

    private final JwtEncoder jwtEncoder;
    private final Clock clock;

    @Autowired
    public JwtAccessTokenService(JwtEncoder jwtEncoder) {
        this(jwtEncoder, Clock.systemUTC());
    }

    JwtAccessTokenService(JwtEncoder jwtEncoder, Clock clock) {
        this.jwtEncoder = jwtEncoder;
        this.clock = clock;
    }

    public String createAccessToken(JwtAccessTokenClaims identity) {
        Instant issuedAt = clock.instant();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .subject(identity.subject())
                .claim("userId", identity.userId())
                .claim("roles", identity.roles())
                .claim("permissions", identity.permissions())
                .claim("tokenVersion", identity.tokenVersion())
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(ACCESS_TOKEN_LIFETIME))
                .id(UUID.randomUUID().toString());
        if (identity.companyId() != null && !identity.companyId().isBlank()) {
            claims.claim("companyId", identity.companyId());
        }
        if (identity.organizationId() != null && !identity.organizationId().isBlank()) {
            claims.claim("organizationId", identity.organizationId());
        }
        if (identity.branchId() != null && !identity.branchId().isBlank()) {
            claims.claim("branchId", identity.branchId());
        }

        return jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(), claims.build())).getTokenValue();
    }
}
