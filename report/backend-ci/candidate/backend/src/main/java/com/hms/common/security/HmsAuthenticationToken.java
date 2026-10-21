package com.hms.common.security;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Collection;

/**
 * Authentication token whose principal is the server-trusted {@link AuthenticatedUser}.
 */
public class HmsAuthenticationToken extends AbstractAuthenticationToken {

    private final AuthenticatedUser principal;
    private final Jwt jwt;

    public HmsAuthenticationToken(AuthenticatedUser principal, Collection<GrantedAuthority> authorities, Jwt jwt) {
        super(authorities);
        this.principal = principal;
        this.jwt = jwt;
        setAuthenticated(true);
    }

    @Override
    public Object getCredentials() {
        return jwt;
    }

    @Override
    public Object getPrincipal() {
        return principal;
    }

    public AuthenticatedUser user() {
        return principal;
    }

    public Jwt jwt() {
        return jwt;
    }
}
