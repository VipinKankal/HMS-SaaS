package com.hms.roles.hospitalowner.profile;

import com.hms.common.exception.ConflictException;
import com.hms.common.response.ApiResponse;
import com.hms.modules.auth.dto.response.MeResponse;
import com.hms.modules.auth.service.MeService;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.service.UserService;
import com.hms.security.AuthorizationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;

@RestController
@RequestMapping("/api/v1/owner/profile")
public class OwnerProfileController {
    private final AuthorizationService authorization;
    private final UserRepository users;
    private final MeService me;

    public OwnerProfileController(AuthorizationService authorization, UserRepository users, MeService me) {
        this.authorization = authorization;
        this.users = users;
        this.me = me;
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
        authorization.requireRole("HOSPITAL_OWNER");
        var user = users.findById(authorization.currentUserId()).orElseThrow();
        authorization.requireOrganizationMatch(user.getOrganizationId());
        String email = UserService.normalizeEmail(request.email());
        if (!email.equalsIgnoreCase(user.getEmail())
                && users.existsByEmailIgnoreCaseAndOrganizationId(email, user.getOrganizationId())) {
            throw new ConflictException("USER_EMAIL_EXISTS", "A user with this email already exists");
        }
        user.setFirstName(request.firstName().trim());
        user.setMiddleName(request.middleName() == null ? null : request.middleName().trim());
        user.setLastName(request.lastName().trim());
        user.setEmail(email);
        user.setPhone(request.phone());
        user.setUpdatedAt(Instant.now());
        users.saveAndFlush(user);
        return ApiResponse.success(me.me(user.getId()), "Profile updated", null);
    }
}
