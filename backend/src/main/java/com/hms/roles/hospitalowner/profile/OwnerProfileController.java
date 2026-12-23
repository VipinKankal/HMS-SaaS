package com.hms.roles.hospitalowner.profile;

import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.response.ApiResponse;
import com.hms.modules.auth.dto.response.MeResponse;
import com.hms.modules.auth.service.EmailChangeService;
import com.hms.modules.auth.service.MeService;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.service.UserService;
import com.hms.security.AuthorizationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/owner/profile")
public class OwnerProfileController {
    private final AuthorizationService authorization;
    private final UserRepository users;
    private final MeService me;
    private final JdbcTemplate jdbc;
    private final EmailChangeService emailChanges;

    public OwnerProfileController(AuthorizationService authorization, UserRepository users, MeService me,
            JdbcTemplate jdbc, EmailChangeService emailChanges) {
        this.authorization = authorization;
        this.users = users;
        this.me = me;
        this.jdbc = jdbc;
        this.emailChanges = emailChanges;
    }

    public record UpdateRequest(
            @Size(max = 100) String firstName,
            @Size(max = 100) String middleName,
            @Size(max = 100) String lastName,
            @Email @Size(max = 255) String email,
            @Pattern(regexp = "[0-9]{10}") String phone,
            @Pattern(regexp = "FEMALE|MALE|NON_BINARY|UNDISCLOSED") String gender,
            @Past LocalDate dateOfBirth,
            @Size(max = 30) String alternateMobile,
            @Email @Size(max = 255) String alternateEmail,
            @Size(max = 1000) String residentialAddress,
            @Size(max = 500) String emergencyContact,
            @Size(max = 50) String preferredLanguage,
            @Size(max = 100) String timeZone,
            @Size(max = 30) String dateFormat) {
        public UpdateRequest(String firstName, String middleName, String lastName, String email, String phone) {
            this(firstName, middleName, lastName, email, phone, null, null, null, null, null, null, null, null, null);
        }
    }

    @PutMapping
    @Transactional
    public ApiResponse<MeResponse> update(@Valid @RequestBody UpdateRequest request) {
        authorization.requireRole("HOSPITAL_OWNER");
        var user = users.findById(authorization.currentUserId()).orElseThrow();
        authorization.requireOrganizationMatch(user.getOrganizationId());

        boolean firstNameSubmitted = request.firstName() != null;
        boolean lastNameSubmitted = request.lastName() != null;
        if (firstNameSubmitted || lastNameSubmitted) {
            if (trim(request.firstName()) == null || trim(request.lastName()) == null) {
                throw new BusinessValidationException("PROFILE_NAME_INVALID", "Both first name and last name are required");
            }
            user.setFirstName(trim(request.firstName()));
            user.setLastName(trim(request.lastName()));
            user.setMiddleName(trim(request.middleName()));
        }

        if (request.email() != null) {
            String email = UserService.normalizeEmail(request.email());
            if (!email.equalsIgnoreCase(user.getEmail())) {
                if (users.existsByEmailIgnoreCaseAndOrganizationId(email, user.getOrganizationId())) {
                    throw new ConflictException("USER_EMAIL_EXISTS",
                            "A user with this email already exists");
                }
                emailChanges.requestForSelf(user.getId(), user.getOrganizationId(),
                        authorization.currentUser().branch().orElse(null), email);
            }
        }
        if (request.phone() != null) {
            user.setPhone(request.phone().trim());
        }
        user.setUpdatedAt(Instant.now());
        users.saveAndFlush(user);

        persistSupportedSettings(user, request);
        MeResponse profile = me.me(user.getId());
        String message = request.email() == null || request.email().equalsIgnoreCase(profile.email())
                ? "Profile updated"
                : "Profile updated. Verify the new email address to complete the change.";
        return ApiResponse.success(profile, message, null);
    }

    private void persistSupportedSettings(User user, UpdateRequest request) {
        ProfileSettings existing = jdbc.query("""
                select gender, date_of_birth, alternate_mobile, alternate_email, residential_address,
                       emergency_contact, preferred_language, time_zone, date_format
                from user_profile_settings where user_id = ?
                """, (rs, row) -> new ProfileSettings(
                        rs.getString("gender"),
                        rs.getDate("date_of_birth") == null ? null : rs.getDate("date_of_birth").toLocalDate(),
                        rs.getString("alternate_mobile"),
                        rs.getString("alternate_email"),
                        rs.getString("residential_address"),
                        rs.getString("emergency_contact"),
                        rs.getString("preferred_language"),
                        rs.getString("time_zone"),
                        rs.getString("date_format")),
                user.getId()).stream().findFirst().orElse(ProfileSettings.empty());

        String gender = request.gender() == null ? existing.gender()
                : request.gender().trim().isEmpty() ? null : normalizeUpper(request.gender());
        LocalDate dateOfBirth = request.dateOfBirth() == null ? existing.dateOfBirth() : request.dateOfBirth();
        String alternateMobile = request.alternateMobile() == null ? existing.alternateMobile() : trim(request.alternateMobile());
        String alternateEmail = request.alternateEmail() == null ? existing.alternateEmail() : normalizeEmail(request.alternateEmail());
        String residentialAddress = request.residentialAddress() == null ? existing.residentialAddress() : trim(request.residentialAddress());
        String emergencyContact = request.emergencyContact() == null ? existing.emergencyContact() : trim(request.emergencyContact());
        String preferredLanguage = request.preferredLanguage() == null ? existing.preferredLanguage() : trim(request.preferredLanguage());
        String timeZone = request.timeZone() == null ? existing.timeZone() : trim(request.timeZone());
        String dateFormat = request.dateFormat() == null ? existing.dateFormat() : trim(request.dateFormat());
        UUID branchId = authorization.currentUser().branch().orElse(null);

        jdbc.update("""
                insert into user_profile_settings(
                    user_id, organization_id, branch_id, gender, date_of_birth, alternate_mobile, alternate_email,
                    residential_address, emergency_contact, preferred_language, time_zone, date_format,
                    created_at, updated_at
                ) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, now(), now())
                on conflict (user_id) do update set
                    organization_id = excluded.organization_id,
                    branch_id = excluded.branch_id,
                    gender = excluded.gender,
                    date_of_birth = excluded.date_of_birth,
                    alternate_mobile = excluded.alternate_mobile,
                    alternate_email = excluded.alternate_email,
                    residential_address = excluded.residential_address,
                    emergency_contact = excluded.emergency_contact,
                    preferred_language = excluded.preferred_language,
                    time_zone = excluded.time_zone,
                    date_format = excluded.date_format,
                    updated_at = now()
                """,
                user.getId(), user.getOrganizationId(), branchId, gender, dateOfBirth,
                alternateMobile, alternateEmail, residentialAddress, emergencyContact,
                preferredLanguage, timeZone, dateFormat);
    }

    private static String trim(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String normalizeEmail(String value) {
        return value == null || value.isBlank() ? null : value.trim().toLowerCase(Locale.ROOT);
    }

    private static String normalizeUpper(String value) {
        return value == null ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    private record ProfileSettings(String gender, LocalDate dateOfBirth, String alternateMobile,
                                   String alternateEmail, String residentialAddress, String emergencyContact,
                                   String preferredLanguage, String timeZone, String dateFormat) {
        private static ProfileSettings empty() {
            return new ProfileSettings(null, null, null, null, null, null, null, null, null);
        }
    }
}
