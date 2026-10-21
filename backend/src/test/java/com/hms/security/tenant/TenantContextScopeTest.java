package com.hms.security.tenant;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class TenantContextScopeTest {

    @AfterEach
    void clear() {
        TenantContextHolder.clear();
    }

    @Test
    void runBindsContextAndClearsItAfter() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        TenantContextScope.run(organizationId, branchId, userId, () ->
                assertThat(TenantContextHolder.require().organizationId()).isEqualTo(organizationId));

        assertThat(TenantContextHolder.current()).isEmpty();
    }

    @Test
    void runRestoresPreviousContextOnExit() {
        UUID outerOrganization = UUID.randomUUID();
        UUID innerOrganization = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        TenantContextScope.run(outerOrganization, branchId, userId, () -> {
            TenantContextScope.run(innerOrganization, branchId, userId, () ->
                    assertThat(TenantContextHolder.require().organizationId()).isEqualTo(innerOrganization));
            assertThat(TenantContextHolder.require().organizationId()).isEqualTo(outerOrganization);
        });
    }

    @Test
    void runClearsContextEvenWhenPayloadThrows() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        AtomicReference<Throwable> captured = new AtomicReference<>();
        try {
            TenantContextScope.run(organizationId, branchId, UUID.randomUUID(), () -> {
                throw new IllegalStateException("boom");
            });
        } catch (IllegalStateException exception) {
            captured.set(exception);
        }

        assertThat(captured).isNotNull();
        assertThat(TenantContextHolder.current()).isEmpty();
    }
}