package com.hms.roles.superadmin.profile;

import com.hms.common.exception.AuthorizationException;
import com.hms.modules.auth.dto.response.MeResponse;
import com.hms.modules.auth.service.EmailChangeService;
import com.hms.modules.auth.service.MeService;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserRepository;
import com.hms.security.AuthorizationService;
import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SuperAdminProfileControllerTest {
    @Mock private AuthorizationService authorization;
    @Mock private UserRepository users;
    @Mock private MeService me;
    @Mock private EmailChangeService emailChanges;
    private SuperAdminProfileController controller;
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() { controller = new SuperAdminProfileController(authorization, users, me, emailChanges); }

    @Test
    void updateRequiresSuperAdminRoleBeforeReadingAnyUser() {
        doThrow(new AuthorizationException("ACCESS_DENIED", "Missing required role: SUPER_ADMIN"))
                .when(authorization).requireRole("SUPER_ADMIN");

        assertThatThrownBy(() -> controller.update(request())).isInstanceOf(AuthorizationException.class);

        verifyNoInteractions(users, me);
    }

    @Test
    void updateChangesOnlyTheAuthenticatedPlatformProfile() {
        User user = new User();
        user.setId(userId);
        user.setEmail("old@example.com");
        user.setFirstName("Old");
        user.setLastName("Name");
        when(authorization.currentUserId()).thenReturn(userId);
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(me.me(userId)).thenReturn(new MeResponse(userId, "old@example.com", "Admin", "", "User", "9876543210", null,
                "ACTIVE", null, null, List.of("SUPER_ADMIN"), List.of(), List.of()));

        var response = controller.update(request());

        assertThat(response.data().email()).isEqualTo("old@example.com");
        assertThat(user.getOrganizationId()).isNull();
        verify(users).saveAndFlush(user);
        verify(emailChanges).requestForSelf(userId, null, null, "admin@example.com");
    }

    @Test
    void requestRejectsInvalidContactInformation() {
        var invalid = new SuperAdminProfileController.UpdateRequest("", null, "", "invalid", "12");
        assertThat(Validation.buildDefaultValidatorFactory().getValidator().validate(invalid)).hasSize(4);
    }

    private SuperAdminProfileController.UpdateRequest request() {
        return new SuperAdminProfileController.UpdateRequest(" Admin ", "", " User ", "ADMIN@example.com", "9876543210");
    }
}
