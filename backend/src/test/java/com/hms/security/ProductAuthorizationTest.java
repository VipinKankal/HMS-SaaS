package com.hms.security;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.hms.common.exception.AuthorizationException;

class ProductAuthorizationTest {
    private final AuthorizationService authorization = new AuthorizationService();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void tenantIdentityCannotCrossIntoAnInactiveOrDifferentProduct() {
        authenticate(new AuthenticatedUser(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                Set.of("DOCTOR"), Set.of(), 0, ProductCode.HMS));

        authorization.requireHmsProduct();
        assertThatThrownBy(() -> authorization.requireProduct(ProductCode.SCHOOL))
                .isInstanceOf(AuthorizationException.class)
                .hasMessageContaining("not authorized for this product");
    }

    private void authenticate(AuthenticatedUser user) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, Set.of()));
    }
}
