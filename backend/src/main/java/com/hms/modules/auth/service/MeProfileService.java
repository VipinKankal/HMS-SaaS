package com.hms.modules.auth.service;

import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.auth.dto.request.MeProfilePhotoRequest;
import com.hms.modules.auth.dto.request.MeProfileRequest;
import com.hms.modules.auth.dto.response.MeProfileResponse;
import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.modules.document.DocumentStorage;
import com.hms.modules.document.util.StorageKeyFactory;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserRepository;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;

@Service
public class MeProfileService {

    private static final int MAX_PHOTO_BYTES = 3 * 1024 * 1024;
    private static final String PHOTO_NOT_FOUND_CODE = "PROFILE_PHOTO_NOT_FOUND";
    private static final String PROFILE_NOT_FOUND_CODE = "USER_NOT_FOUND";

    private final AuthorizationService authorization;
    private final UserRepository userRepository;
    private final BranchRepository branchRepository;
    private final OrganizationRepository organizationRepository;
    private final JdbcTemplate jdbc;
    private final MeService meService;
    private final DocumentStorage documentStorage;
    private final StorageKeyFactory storageKeyFactory;
    private final AuditService auditService;
    private final EmailChangeService emailChangeService;

    public MeProfileService(AuthorizationService authorization, UserRepository userRepository,
                            BranchRepository branchRepository, OrganizationRepository organizationRepository,
                            JdbcTemplate jdbc, MeService meService, DocumentStorage documentStorage,
                            StorageKeyFactory storageKeyFactory, AuditService auditService,
                            EmailChangeService emailChangeService) {
        this.authorization = authorization;
        this.userRepository = userRepository;
        this.branchRepository = branchRepository;
        this.organizationRepository = organizationRepository;
        this.jdbc = jdbc;
        this.meService = meService;
        this.documentStorage = documentStorage;
        this.storageKeyFactory = storageKeyFactory;
        this.auditService = auditService;
        this.emailChangeService = emailChangeService;
    }

    @Transactional(readOnly = true)
    public MeProfileResponse getProfile() {
        User user = currentUser();
        UUID organizationId = authorization.requireOrganizationId();
        ProfileSettings settings = settings(user);
        Branch branch = authorization.currentUser().branch()
                .flatMap(branchId -> branchRepository.findByIdAndOrganizationId(branchId, organizationId))
                .orElse(null);
        Organization organization = organizationRepository.findById(organizationId).orElse(null);
        String department = jdbc.query(
                "select d.name from user_departments ud join departments d on d.id = ud.department_id "
                        + "where ud.user_id = ? and ud.status = 'ACTIVE' order by d.name limit 1",
                (rs, row) -> rs.getString(1), user.getId()).stream().findFirst().orElse(null);
        StaffProfessionalDetails staffDetails = staffProfessionalDetails(user.getId());
        String branchAddress = branch == null ? null : joinAddress(
                branch.getAddressLine1(), branch.getCity(), branch.getState(), branch.getPostalCode());
        String role = meService.me(user.getId()).roles().stream().findFirst().orElse(null);
        return new MeProfileResponse(
                user.getId(),
                fullName(user),
                user.getEmail(),
                user.getPhone(),
                user.getEmployeeCode(),
                settings.gender(),
                settings.dateOfBirth(),
                settings.alternateMobile(),
                settings.alternateEmail(),
                settings.residentialAddress(),
                settings.emergencyContact(),
                settings.designation(),
                settings.employmentType(),
                settings.joiningDate(),
                staffDetails.qualification(),
                staffDetails.specialization(),
                staffDetails.registrationNumber(),
                staffDetails.registrationAuthority(),
                staffDetails.registrationJurisdiction(),
                staffDetails.doctorLevel(),
                staffDetails.experienceYears(),
                staffDetails.consultationModes(),
                settings.preferredLanguage(),
                settings.timeZone(),
                settings.dateFormat(),
                settings.profilePhotoStorageKey() != null,
                user.getAccountStatus(),
                user.getCreatedAt(),
                user.getLastLoginAt(),
                role,
                organizationId,
                organization == null ? null : organization.getName(),
                organization == null ? null : organization.getCode(),
                organization == null ? null : organization.getStatus(),
                organization == null ? null : organization.getOwnerName(),
                organization == null ? null : organization.getOwnerEmail(),
                organization == null ? null : organization.getOwnerMobile(),
                branch == null ? null : branch.getId(),
                branch == null ? null : branch.getName(),
                branch == null ? null : branch.getCode(),
                branch == null ? null : branch.getStatus(),
                branchAddress,
                department,
                settings.designation(),
                null);
    }

    @Transactional
    public MeProfileResponse updateProfile(MeProfileRequest request) {
        User user = currentUser();
        UUID organizationId = authorization.requireOrganizationId();
        if (!organizationId.equals(user.getOrganizationId())) {
            throw new ResourceNotFoundException(PROFILE_NOT_FOUND_CODE, "Current account was not found");
        }
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (!email.equalsIgnoreCase(user.getEmail())) {
            emailChangeService.requestForSelf(user.getId(), organizationId,
                    authorization.currentUser().branch().orElse(null), email);
        }
        String[] nameParts = request.fullName().trim().split("\\s+");
        if (nameParts.length < 2) {
            throw new BusinessValidationException("PROFILE_NAME_INVALID",
                    "Enter both a first and last name");
        }
        ProfileSettings existing = settings(user);
        boolean hospitalAdmin = authorization.hasRole("HOSPITAL_ADMIN");
        if (!hospitalAdmin
                && (request.designation() != null
                    || request.employmentType() != null
                    || request.joiningDate() != null)) {
            throw new BusinessValidationException("PROFILE_EMPLOYMENT_READ_ONLY",
                    "Employment profile fields are managed for this role");
        }
        String designation = hospitalAdmin ? trim(request.designation()) : existing.designation();
        String employmentType = hospitalAdmin
                ? normalizeEmploymentType(request.employmentType()) : existing.employmentType();
        java.time.LocalDate joiningDate = hospitalAdmin ? request.joiningDate() : existing.joiningDate();
        if (request.dateOfBirth() != null && joiningDate != null
                && !joiningDate.isAfter(request.dateOfBirth())) {
            throw new BusinessValidationException("PROFILE_JOINING_DATE_INVALID",
                    "Joining date must be after date of birth");
        }

        user.setFirstName(nameParts[0]);
        user.setMiddleName(nameParts.length > 2
                ? String.join(" ", java.util.Arrays.copyOfRange(nameParts, 1, nameParts.length - 1))
                : null);
        user.setLastName(nameParts[nameParts.length - 1]);
        user.setPhone(trim(request.mobile()));
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);

        UUID branchId = authorization.currentUser().branch().orElse(null);
        jdbc.update("""
                insert into user_profile_settings(
                    user_id, organization_id, branch_id, gender, date_of_birth, alternate_mobile, alternate_email,
                    residential_address, emergency_contact, designation, employment_type, joining_date,
                    preferred_language, time_zone, date_format, created_at, updated_at
                ) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, now(), now())
                on conflict (user_id) do update set
                    organization_id = excluded.organization_id,
                    branch_id = excluded.branch_id,
                    gender = excluded.gender,
                    date_of_birth = excluded.date_of_birth,
                    alternate_mobile = excluded.alternate_mobile,
                    alternate_email = excluded.alternate_email,
                    residential_address = excluded.residential_address,
                    emergency_contact = excluded.emergency_contact,
                    designation = excluded.designation,
                    employment_type = excluded.employment_type,
                    joining_date = excluded.joining_date,
                    preferred_language = excluded.preferred_language,
                    time_zone = excluded.time_zone,
                    date_format = excluded.date_format,
                    updated_at = now()
                """,
                user.getId(), organizationId, branchId, normalizeGender(request.gender()), request.dateOfBirth(),
                trim(request.alternateMobile()), normalizeEmail(request.alternateEmail()),
                trim(request.residentialAddress()), trim(request.emergencyContact()), designation,
                employmentType, joiningDate,
                trim(request.preferredLanguage()), trim(request.timeZone()), trim(request.dateFormat()));
        auditService.record(AuditService.AuditEntry.of("USER", "USER_PROFILE_UPDATED", "User", user.getId()));
        return getProfile();
    }

    @Transactional
    public void uploadPhoto(MeProfilePhotoRequest request) {
        User user = currentUser();
        UUID organizationId = authorization.requireOrganizationId();
        String mimeType = normalizePhotoMimeType(request.mimeType());
        byte[] content;
        try {
            content = Base64.getDecoder().decode(request.contentBase64());
        } catch (IllegalArgumentException ex) {
            throw new BusinessValidationException("PROFILE_PHOTO_INVALID", "Profile photo content is invalid");
        }
        if (content.length == 0 || content.length > MAX_PHOTO_BYTES) {
            throw new BusinessValidationException("PROFILE_PHOTO_SIZE_INVALID",
                    "Profile photo must be between 1 byte and 3 MB");
        }

        String storageKey = storageKeyFactory.newKey(organizationId, request.fileName());
        documentStorage.store(storageKey, content);
        String oldStorageKey = settings(user).profilePhotoStorageKey();
        UUID branchId = authorization.currentUser().branch().orElse(null);
        try {
            jdbc.update("""
                    insert into user_profile_settings(
                        user_id, organization_id, branch_id, profile_photo_storage_key,
                        profile_photo_mime_type, created_at, updated_at
                    ) values (?, ?, ?, ?, ?, now(), now())
                    on conflict (user_id) do update set
                        organization_id = excluded.organization_id,
                        branch_id = excluded.branch_id,
                        profile_photo_storage_key = excluded.profile_photo_storage_key,
                        profile_photo_mime_type = excluded.profile_photo_mime_type,
                        updated_at = now()
                    """, user.getId(), organizationId, branchId, storageKey, mimeType);
        } catch (RuntimeException ex) {
            documentStorage.delete(storageKey);
            throw ex;
        }
        if (oldStorageKey != null && !oldStorageKey.equals(storageKey)) {
            documentStorage.delete(oldStorageKey);
        }
        auditService.record(AuditService.AuditEntry.of("USER", "USER_PROFILE_PHOTO_UPDATED", "User", user.getId()));
    }

    @Transactional
    public void removePhoto() {
        User user = currentUser();
        String storageKey = settings(user).profilePhotoStorageKey();
        if (storageKey != null) {
            jdbc.update("update user_profile_settings set profile_photo_storage_key = null, "
                            + "profile_photo_mime_type = null, updated_at = now() where user_id = ?",
                    user.getId());
            documentStorage.delete(storageKey);
            auditService.record(AuditService.AuditEntry.of("USER", "USER_PROFILE_PHOTO_REMOVED", "User", user.getId()));
        }
    }

    @Transactional(readOnly = true)
    public ProfilePhoto profilePhoto() {
        ProfileSettings settings = settings(currentUser());
        String key = settings.profilePhotoStorageKey();
        if (key == null || !documentStorage.exists(key)) {
            throw new ResourceNotFoundException(PHOTO_NOT_FOUND_CODE, "Profile photo not found");
        }
        return new ProfilePhoto(documentStorage.retrieve(key), settings.profilePhotoMimeType());
    }

    private User currentUser() {
        authorization.requireAnyRole(
                "HOSPITAL_OWNER",
                "HOSPITAL_ADMIN",
                "DOCTOR",
                "RECEPTIONIST",
                "LABORATORY_STAFF",
                "RADIOLOGY_STAFF");
        return userRepository.findById(authorization.currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException(PROFILE_NOT_FOUND_CODE, "Current account not found"));
    }

    private ProfileSettings settings(User user) {
        ProfileSettings settings = jdbc.query("""
                select gender, date_of_birth, alternate_mobile, alternate_email, residential_address,
                       emergency_contact, designation, employment_type, joining_date, preferred_language,
                       time_zone, date_format, profile_photo_storage_key, profile_photo_mime_type
                from user_profile_settings where user_id = ?
                """, (rs, row) -> new ProfileSettings(
                rs.getString("gender"),
                rs.getDate("date_of_birth") == null ? null : rs.getDate("date_of_birth").toLocalDate(),
                rs.getString("alternate_mobile"), rs.getString("alternate_email"),
                rs.getString("residential_address"), rs.getString("emergency_contact"),
                rs.getString("designation"), rs.getString("employment_type"),
                rs.getDate("joining_date") == null ? null : rs.getDate("joining_date").toLocalDate(),
                rs.getString("preferred_language"), rs.getString("time_zone"), rs.getString("date_format"),
                rs.getString("profile_photo_storage_key"), rs.getString("profile_photo_mime_type")),
                user.getId()).stream().findFirst().orElse(ProfileSettings.empty());

        return jdbc.query("""
                select details->>'gender' as gender,
                       case
                           when jsonb_typeof(details->'dateOfBirth') = 'array'
                           then to_char(make_date(
                               (details->'dateOfBirth'->>0)::int,
                               (details->'dateOfBirth'->>1)::int,
                               (details->'dateOfBirth'->>2)::int), 'YYYY-MM-DD')
                           else details->>'dateOfBirth'
                       end as date_of_birth,
                       details->>'residentialAddress' as residential_address,
                       details->>'designation' as designation,
                       details->>'employmentType' as employment_type,
                       case
                           when jsonb_typeof(details->'joiningDate') = 'array'
                           then to_char(make_date(
                               (details->'joiningDate'->>0)::int,
                               (details->'joiningDate'->>1)::int,
                               (details->'joiningDate'->>2)::int), 'YYYY-MM-DD')
                           else details->>'joiningDate'
                       end as joining_date
                from staff_professional_details where user_id = ?
                """, (rs, row) -> new ProfileSettings(
                rs.getString("gender") != null ? rs.getString("gender") : settings.gender(),
                parseLocalDate(rs.getString("date_of_birth")) != null
                        ? parseLocalDate(rs.getString("date_of_birth")) : settings.dateOfBirth(),
                settings.alternateMobile(), settings.alternateEmail(),
                rs.getString("residential_address") != null
                        ? rs.getString("residential_address") : settings.residentialAddress(),
                settings.emergencyContact(),
                rs.getString("designation") != null
                        ? rs.getString("designation") : settings.designation(),
                rs.getString("employment_type") != null
                        ? rs.getString("employment_type") : settings.employmentType(),
                parseLocalDate(rs.getString("joining_date")) != null
                        ? parseLocalDate(rs.getString("joining_date")) : settings.joiningDate(),
                settings.preferredLanguage(), settings.timeZone(), settings.dateFormat(),
                settings.profilePhotoStorageKey(), settings.profilePhotoMimeType()),
                user.getId()).stream().findFirst().orElse(settings);
    }

    private static java.time.LocalDate parseLocalDate(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return java.time.LocalDate.parse(value);
        } catch (java.time.format.DateTimeParseException ignored) {
            return null;
        }
    }

    private StaffProfessionalDetails staffProfessionalDetails(UUID userId) {
        return jdbc.query("""
                select details->>'qualification' as qualification,
                       details->>'specialization' as specialization,
                       registration_number,
                       details->>'medicalCouncil' as medical_council,
                       details->>'registrationJurisdiction' as registration_jurisdiction,
                       details->>'doctorLevel' as doctor_level,
                       details->>'experienceYears' as experience_years,
                       details->>'consultationModes' as consultation_modes
                from staff_professional_details where user_id = ?
                """, (rs, row) -> new StaffProfessionalDetails(
                rs.getString("qualification"),
                rs.getString("specialization"),
                rs.getString("registration_number"),
                rs.getString("medical_council"),
                rs.getString("registration_jurisdiction"),
                rs.getString("doctor_level"),
                rs.getString("experience_years"),
                rs.getString("consultation_modes")),
                userId).stream().findFirst().orElse(StaffProfessionalDetails.empty());
    }

    private static String fullName(User user) {
        return java.util.stream.Stream.of(user.getFirstName(), user.getMiddleName(), user.getLastName())
                .filter(value -> value != null && !value.isBlank())
                .collect(java.util.stream.Collectors.joining(" "));
    }

    private static String joinAddress(String... parts) {
        return java.util.Arrays.stream(parts).filter(part -> part != null && !part.isBlank())
                .collect(java.util.stream.Collectors.joining(", "));
    }

    private static String normalizeGender(String value) {
        return value == null || value.isBlank() ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    private static String normalizeEmploymentType(String value) {
        return value == null || value.isBlank() ? null : value.trim().toUpperCase(Locale.ROOT).replace('-', '_');
    }

    private static String normalizeEmail(String value) {
        return value == null || value.isBlank() ? null : value.trim().toLowerCase(Locale.ROOT);
    }

    private static String normalizePhotoMimeType(String value) {
        String mimeType = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        if (!ListHolder.ALLOWED_PHOTO_MIME_TYPES.contains(mimeType)) {
            throw new BusinessValidationException("PROFILE_PHOTO_TYPE_INVALID",
                    "Profile photo must be a JPEG, PNG, or WebP image");
        }
        return mimeType;
    }

    private static String trim(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public record ProfilePhoto(byte[] content, String mimeType) { }

    private record ProfileSettings(String gender, java.time.LocalDate dateOfBirth, String alternateMobile,
                                   String alternateEmail, String residentialAddress, String emergencyContact,
                                   String designation, String employmentType, java.time.LocalDate joiningDate,
                                   String preferredLanguage, String timeZone, String dateFormat,
                                   String profilePhotoStorageKey, String profilePhotoMimeType) {
        private static ProfileSettings empty() {
            return new ProfileSettings(null, null, null, null, null, null, null, null, null, null, null, null,
                    null, null);
        }
    }

    private record StaffProfessionalDetails(
            String qualification,
            String specialization,
            String registrationNumber,
            String registrationAuthority,
            String registrationJurisdiction,
            String doctorLevel,
            String experienceYears,
            String consultationModes) {
        private static StaffProfessionalDetails empty() {
            return new StaffProfessionalDetails(null, null, null, null, null, null, null, null);
        }
    }

    private static final class ListHolder {
        private static final java.util.Set<String> ALLOWED_PHOTO_MIME_TYPES =
                java.util.Set.of("image/jpeg", "image/png", "image/webp");
    }
}
