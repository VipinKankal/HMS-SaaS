package com.hms.roles.hospitalowner.profile;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.ConflictException;
import com.hms.modules.auth.dto.response.MeResponse;
import com.hms.modules.auth.service.MeService;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserRepository;
import com.hms.security.AuthorizationService;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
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
class OwnerProfileControllerTest {
    @Mock private AuthorizationService authorization;
    @Mock private UserRepository users;
    @Mock private MeService me;
    private OwnerProfileController controller;
    private final UUID userId = UUID.randomUUID();
    private final UUID organizationId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        controller = new OwnerProfileController(authorization, users, me);
    }

    @Test
    void updateRequiresHospitalOwnerRoleBeforeReadingAnyUser() {
        doThrow(new AuthorizationException("ACCESS_DENIED", "Missing required role: HOSPITAL_OWNER"))
                .when(authorization).requireRole("HOSPITAL_OWNER");

        assertThatThrownBy(() -> controller.update(request()))
                .isInstanceOf(AuthorizationException.class);

        verifyNoInteractions(users, me);
    }

    @Test
    void updateRejectsEmailAlreadyUsedWithinTheOwnersOrganization() {
        User user = user();
        when(authorization.currentUserId()).thenReturn(userId);
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(users.existsByEmailIgnoreCaseAndOrganizationId("new@example.com", organizationId)).thenReturn(true);

        assertThatThrownBy(() -> controller.update(request()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("email already exists");

        verify(authorization).requireRole("HOSPITAL_OWNER");
        verify(authorization).requireOrganizationMatch(organizationId);
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void updateEditsOnlyTheAuthenticatedOwnersPersonalFields() {
        User user = user();
        when(authorization.currentUserId()).thenReturn(userId);
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(me.me(userId)).thenReturn(new MeResponse(userId, "new@example.com", "New", "", "Name", "9876543210", null,
                "ACTIVE", organizationId, null, List.of("HOSPITAL_OWNER"), List.of(), List.of()));

        var response = controller.update(request());

        assertThat(response.data().email()).isEqualTo("new@example.com");
        assertThat(user.getFirstName()).isEqualTo("New");
        assertThat(user.getLastName()).isEqualTo("Name");
        assertThat(user.getOrganizationId()).isEqualTo(organizationId);
        verify(users).saveAndFlush(user);
    }

    @Test
    void requestRequiresValidContactInformation() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        var invalid = new OwnerProfileController.UpdateRequest("", null, "", "not-an-email", "123");

        assertThat(validator.validate(invalid)).hasSize(4);
    }

    private OwnerProfileController.UpdateRequest request() {
        return new OwnerProfileController.UpdateRequest(" New ", "", " Name ", "NEW@example.com", "9876543210");
    }

    private User user() {
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(organizationId);
        user.setEmail("old@example.com");
        user.setFirstName("Old");
        user.setLastName("Name");
        return user;
    }
}
