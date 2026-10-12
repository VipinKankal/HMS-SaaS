package com.hms.common.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import java.util.ArrayList;
import java.util.List;

@Component
public class HmsJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {
    private final JwtIdentityService identities;

    public HmsJwtAuthenticationConverter(JwtIdentityService identities) { this.identities = identities; }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        AuthenticatedUser user = identities.authenticate(jwt);
        List<GrantedAuthority> authorities = new ArrayList<>();
        user.permissions().forEach(permission -> authorities.add(new SimpleGrantedAuthority(permission)));
        user.roles().forEach(role -> authorities.add(new SimpleGrantedAuthority("ROLE_" + role)));
        return new HmsAuthenticationToken(user, authorities, jwt);
    }
}
