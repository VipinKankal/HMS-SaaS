package com.hms.roles.superadmin.profile;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.response.ApiResponse;
import com.hms.modules.auth.dto.response.MeResponse;
import com.hms.modules.auth.service.EmailChangeService;
import com.hms.modules.auth.service.MeService;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.service.UserService;
import com.hms.security.AuthorizationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/super-admin/profile")
public class SuperAdminProfileController {
    private final AuthorizationService authorization;
    private final UserRepository users;
    private final MeService me;
    private final EmailChangeService emailChanges;

    public SuperAdminProfileController(AuthorizationService authorization, UserRepository users, MeService me,
            EmailChangeService emailChanges) {
        this.authorization = authorization;
        this.users = users;
        this.me = me;
        this.emailChanges = emailChanges;
    }

    public record UpdateRequest(
            @NotBlank @Size(max = 100) String firstName,
            @Size(max = 100) String middleName,
            @NotBlank @Size(max = 100) String lastName,
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Pattern(regexp = "[0-9]{10}") String phone) { }

    @PutMapping
    @Transactional
    public ApiResponse<MeResponse> update(@Valid @RequestBody UpdateRequest request) {
        authorization.requireRole("SUPER_ADMIN");
        var user = users.findById(authorization.currentUserId()).orElseThrow();
        if (user.getOrganizationId() != null) {
            throw new AuthorizationException("SUPER_ADMIN_CONTEXT_REQUIRED", "Super admin profile must not belong to an organization");
        }
        String email = UserService.normalizeEmail(request.email());
        if (!email.equalsIgnoreCase(user.getEmail())) {
            emailChanges.requestForSelf(user.getId(), null, null, email);
        }
        user.setFirstName(request.firstName().trim());
        user.setMiddleName(request.middleName() == null ? null : request.middleName().trim());
        user.setLastName(request.lastName().trim());
        user.setPhone(request.phone());
        user.setUpdatedAt(Instant.now());
        users.saveAndFlush(user);
        MeResponse profile = me.me(user.getId());
        String message = email.equalsIgnoreCase(profile.email())
                ? "Profile updated"
                : "Profile updated. Verify the new email address to complete the change.";
        return ApiResponse.success(profile, message, null);
    }
}
