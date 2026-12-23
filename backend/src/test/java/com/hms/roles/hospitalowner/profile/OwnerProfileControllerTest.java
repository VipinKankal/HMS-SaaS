package com.hms.roles.hospitalowner.profile;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.ConflictException;
import com.hms.modules.auth.dto.response.MeResponse;
import com.hms.modules.auth.service.EmailChangeService;
import com.hms.modules.auth.service.MeService;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserRepository;
import com.hms.security.AuthorizationService;
import com.hms.security.AuthenticatedUser;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.isNull;

@ExtendWith(MockitoExtension.class)
class OwnerProfileControllerTest {
    @Mock private AuthorizationService authorization;
    @Mock private UserRepository users;
    @Mock private MeService me;
    @Mock private JdbcTemplate jdbc;
    @Mock private EmailChangeService emailChanges;
    private OwnerProfileController controller;
    private final UUID userId = UUID.randomUUID();
    private final UUID organizationId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        controller = new OwnerProfileController(authorization, users, me, jdbc, emailChanges);
        lenient().when(authorization.currentUser()).thenReturn(
                new AuthenticatedUser(userId, organizationId, null,
                        Set.of("HOSPITAL_OWNER"), Set.of(), 1));
        lenient().doAnswer(invocation -> List.of())
                .when(jdbc).query(anyString(), org.mockito.ArgumentMatchers.<RowMapper<Object>>any(), eq(userId));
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
        when(me.me(userId)).thenReturn(new MeResponse(userId, "old@example.com", "New", "", "Name", "9876543210", null,
                "ACTIVE", organizationId, null, List.of("HOSPITAL_OWNER"), List.of(), List.of()));

        var response = controller.update(request());

        assertThat(response.data().email()).isEqualTo("old@example.com");
        assertThat(user.getFirstName()).isEqualTo("New");
        assertThat(user.getLastName()).isEqualTo("Name");
        assertThat(user.getOrganizationId()).isEqualTo(organizationId);
        verify(users).saveAndFlush(user);
        verify(emailChanges).requestForSelf(userId, organizationId, null, "new@example.com");
    }

    @Test
    void requestRequiresValidContactInformation() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        var invalid = new OwnerProfileController.UpdateRequest("", null, "", "not-an-email", "123");
        assertThat(validator.validate(invalid)).hasSizeGreaterThanOrEqualTo(2);
    }

    @Test
    void partialUpdatePersistsOnlySubmittedOwnerSettings() {
        User user = user();
        when(authorization.currentUserId()).thenReturn(userId);
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(me.me(userId)).thenReturn(new MeResponse(userId, "old@example.com", "Old", "", "Name", "9876543210",
                null, "ACTIVE", organizationId, null, List.of("HOSPITAL_OWNER"), List.of(), List.of()));

        var partial = new OwnerProfileController.UpdateRequest(
                null, null, null, null, null,
                "MALE", null, null, null, null, null,
                "English", "Asia/Kolkata", "DD/MM/YYYY");

        var response = controller.update(partial);

        assertThat(response.data().id()).isEqualTo(userId);
        verify(users).saveAndFlush(user);
        verify(jdbc).update(contains("on conflict (user_id) do update"),
                eq(userId), eq(organizationId), isNull(), eq("MALE"), isNull(),
                isNull(), isNull(), isNull(), isNull(),
                eq("English"), eq("Asia/Kolkata"), eq("DD/MM/YYYY"));
    }

    @Test
    void crossTenantUpdateCannotBypassOwnerOrganizationMatch() {
        User user = user();
        user.setOrganizationId(UUID.randomUUID());
        when(authorization.currentUserId()).thenReturn(userId);
        when(users.findById(userId)).thenReturn(Optional.of(user));
        doThrow(new AuthorizationException("TENANT_MISMATCH", "Organization mismatch"))
                .when(authorization).requireOrganizationMatch(user.getOrganizationId());

        assertThatThrownBy(() -> controller.update(request()))
                .isInstanceOf(AuthorizationException.class);

        verify(users, never()).saveAndFlush(any());
        verifyNoInteractions(jdbc);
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
