
import { apiFetch } from '../../../../../services/apiClient';

const STAFF_ROLE_CODES = {
    Doctor: 'DOCTOR',
    Receptionist: 'RECEPTIONIST',
    'Lab staff': 'LABORATORY_STAFF',
    'Radiology staff': 'RADIOLOGY_STAFF',
};

const STAFF_ROLE_LABELS = {
    DOCTOR: 'Doctor',
    RECEPTIONIST: 'Receptionist',
    LABORATORY_STAFF: 'Lab staff',
    RADIOLOGY_STAFF: 'Radiology staff',
};

function normalizePhone(value = '') {
    // The staff form accepts a 10-digit Indian mobile number.
    const raw = String(value).trim();
    const digits = raw.replace(/\D/g, '');
    if (/^\+/.test(raw)) return `+${digits}`;
    if (/^0091/.test(digits)) return `+${digits.slice(2)}`;
    if (digits.length === 10) return `+91${digits}`;
    if (digits.length === 12 && digits.startsWith('91')) return `+${digits}`;
    return digits ? `+${digits}` : '';
}

function formatStatus(value) {
    if (!value) return 'Unknown';

    return String(value)
        .toLowerCase()
        .replaceAll('_', ' ')
        .replace(/\b\w/g, (letter) => letter.toUpperCase());
}


function normalizeStaffRecord(record) {
    const roleCode = Array.isArray(record.roleCodes)
        ? record.roleCodes[0] || ''
        : Array.isArray(record.roles)
            ? record.roles[0] || ''
            : record.roleCode || '';

    return {
        ...record,

        id: record.id,
        staffId: record.employeeCode || record.id || '',

        firstName: record.firstName || '',
        middleName: record.middleName || '',
        lastName: record.lastName || '',

        mobile: record.phone || '',

        roleCode,
        role: STAFF_ROLE_LABELS[roleCode] || formatStatus(roleCode),

        status: formatStatus(record.employmentStatus),
        accountStatus: formatStatus(record.accountStatus),
        rolePosition: record.departmentNames || '',
        departmentId: record.departmentId || '',
    };
}

function toApiGender(value) {
    return {
        Female: 'FEMALE',
        Male: 'MALE',
        'Non-binary': 'OTHER',
        'Prefer not to say': 'UNDISCLOSED',
    }[value] || value || null;
}

function toApiEmploymentType(value) {
    return value ? value.toUpperCase().replaceAll('-', '_').replaceAll(' ', '_') : null;
}

function fromApiGender(value) {
    return {
        FEMALE: 'Female',
        MALE: 'Male',
        OTHER: 'Non-binary',
        UNDISCLOSED: 'Prefer not to say',
    }[value] || formatStatus(value);
}

function fromApiEmploymentType(value) {
    return {
        FULL_TIME: 'Full-time',
        PART_TIME: 'Part-time',
        CONTRACT: 'Contract',
        VISITING: 'Visiting',
    }[value] || formatStatus(value);
}

export function buildProfessionalDetails(draft) {
    return {
        gender: toApiGender(draft.gender),
        dateOfBirth: draft.dateOfBirth || null,
        residentialAddress: draft.residentialAddress?.trim() || null,
        qualification: draft.professionalQualification || null,
        doctorLevel: draft.role === 'Doctor' ? draft.doctorLevel?.trim() || null : null,
        registrationNumber: draft.registrationNumber || null,
        medicalCouncil: draft.registrationAuthority || null,
        registrationJurisdiction: draft.registrationJurisdiction || null,
        specialization: draft.specialization || null,
        designation: draft.designation || null,
        employmentType: toApiEmploymentType(draft.employmentType),
        joiningDate: draft.joiningDate || null,
        experienceYears:
            draft.experienceYears === '' || draft.experienceYears == null
                ? null
                : Number(draft.experienceYears),
        consultationModes: draft.consultationModes?.trim() || null,
        assignedDesk: draft.deskAssignment || null,
        laboratorySection: draft.labSection || null,
        imagingExpertise: draft.modalityExpertise || null,
    };
}

export function buildStaffOnboardPayload(draft, sendInvitation, requestKey) {
    const roleCode = STAFF_ROLE_CODES[draft.role];

    if (!roleCode) {
        throw new Error(`Unsupported staff role: ${draft.role}`);
    }

    const phone = normalizePhone(draft.mobile);

    if (!/^\+[1-9][0-9]{6,14}$/.test(phone)) {
        throw new Error(
            'Enter a valid international mobile number, for example +919876543210.'
        );
    }

    return {
        firstName: draft.firstName.trim(),
        middleName: draft.middleName?.trim() || null,
        lastName: draft.lastName.trim(),
        email: draft.email.trim().toLowerCase(),
        phone,
        roleCode,
        departmentId: draft.departmentId || null,
        doctorLevel: draft.role === 'Doctor' ? draft.doctorLevel?.trim() || null : null,
        professionalDetails: buildProfessionalDetails(draft),
        sendInvitation: Boolean(sendInvitation),
        requestKey,
    };
}

function normalizeProfile(profile, professionalDetails = {}) {
    const roleCode = profile.roles?.[0]?.code || profile.roleCode || profile.roleCodes?.[0] || '';
    const role = STAFF_ROLE_LABELS[roleCode] || formatStatus(roleCode);
    const details = professionalDetails.details || professionalDetails;
    const departmentNames = Array.isArray(profile.departments)
        ? profile.departments.map((department) => department.name).filter(Boolean).join(', ')
        : profile.departmentNames || '';

    return {
        ...normalizeStaffRecord({
            ...profile,
            roleCode,
            employmentStatus: profile.employmentStatus,
        }),
        departmentId: profile.departments?.[0]?.departmentId || '',
        departmentName: departmentNames,
        role,
        middleName: profile.middleName || '',
        doctorLevel: details.doctorLevel || profile.doctorLevel || '',
        professionalQualification: details.qualification || '',
        experienceYears: details.experienceYears ?? '',
        consultationModes: details.consultationModes || '',
        gender: details.gender ? fromApiGender(details.gender) : '',
        dateOfBirth: details.dateOfBirth || '',
        residentialAddress: details.residentialAddress || '',
        specialization: details.specialization || '',
        registrationNumber: details.registrationNumber || '',
        registrationAuthority: details.medicalCouncil || '',
        registrationJurisdiction: details.registrationJurisdiction || '',
        designation: details.designation || '',
        employmentType: details.employmentType ? fromApiEmploymentType(details.employmentType) : '',
        joiningDate: details.joiningDate || '',
        deskAssignment: details.assignedDesk || '',
        labSection: details.laboratorySection || '',
        modalityExpertise: details.imagingExpertise || '',
        credentialStatus: professionalDetails.credentialStatus || '',
    };
}

async function readApiResponse(response) {
    let body;
    try {
        body = await response.json();
    } catch {
        if (response.ok) {
            throw new Error(`Staff request returned an invalid response (${response.status}).`);
        }
        body = null;
    }

    if (!response.ok || body?.success === false) {
        const error = new Error(
            body?.error?.message ||
            body?.message ||
            `Staff request failed (${response.status}).`
        );
        error.code = body?.error?.code || body?.code;
        error.status = response.status;
        throw error;
    }

    return body?.data ?? body;
}

export async function createStaff(draft, sendInvitation, requestKey) {
    const payload = buildStaffOnboardPayload(
        draft,
        sendInvitation,
        requestKey
    );

    const response = await apiFetch('/api/v1/staff/onboarding', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
        },
        body: JSON.stringify(payload),
    });

    return readApiResponse(response);
}

export async function updateStaff(staffId, draft) {
    const phone = normalizePhone(draft.mobile);
    if (!/^\+[1-9][0-9]{6,14}$/.test(phone)) {
        throw new Error(
            'Enter a valid international mobile number, for example +919876543210.'
        );
    }

    const response = await apiFetch(`/api/v1/staff/${staffId}/profile`, {
        method: 'PATCH',
        headers: {
            'Content-Type': 'application/json',
        },
        body: JSON.stringify({
            firstName: draft.firstName.trim(),
            middleName: draft.middleName?.trim() || null,
            lastName: draft.lastName.trim(),
            email: draft.email.trim().toLowerCase(),
            phone,
            departmentId: draft.departmentId || null,
            professionalDetails: {
                ...buildProfessionalDetails(draft),
                doctorLevel: draft.role === 'Doctor' ? draft.doctorLevel?.trim() || null : null,
            },
        }),
    });

    return readApiResponse(response);
}

export async function changeStaffEmploymentStatus(staffId, status, reason, member) {
    const response = await apiFetch(`/api/v1/staff/${staffId}/profile`, {
        method: 'PATCH',
        headers: {
            'Content-Type': 'application/json',
        },
        body: JSON.stringify({
            firstName: member.firstName,
            middleName: member.middleName || null,
            lastName: member.lastName,
            email: member.email,
            phone: normalizePhone(member.mobile),
            employmentStatus: status.toUpperCase(),
            reason: reason.trim(),
        }),
    });

    return readApiResponse(response);
}

export async function removeStaff(staffId, reason) {
    const response = await apiFetch(`/api/v1/staff/${staffId}/remove`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
        },
        body: JSON.stringify({ reason: reason.trim() }),
    });

    return readApiResponse(response);
}

export async function resendStaffInvitation(staffId) {
    const response = await apiFetch(`/api/v1/staff/${staffId}/access/resend-invitation`, {
        method: 'POST',
    });

    return readApiResponse(response);
}

export async function sendStaffPasswordReset(staffId) {
    const response = await apiFetch(`/api/v1/staff/${staffId}/access/password-reset`, {
        method: 'POST',
    });

    return readApiResponse(response);
}

export async function getStaffProfile(staffId) {
    const [profileResponse, detailsResponse] = await Promise.all([
        apiFetch(`/api/v1/staff/${staffId}/profile`, { method: 'GET' }),
        apiFetch(`/api/v1/staff/${staffId}/professional-details`, { method: 'GET' }),
    ]);

    const [profile, professionalDetails] = await Promise.all([
        readApiResponse(profileResponse),
        readApiResponse(detailsResponse),
    ]);

    return normalizeProfile(profile, professionalDetails);
}

export async function getStaffDirectory(params = {}) {
    const query = new URLSearchParams();

    if (params.page !== undefined) {
        query.set('page', String(params.page));
    }

    if (params.size !== undefined) {
        query.set('size', String(params.size));
    }
    if (params.query) {
        query.set('query', params.query);
    }
    if (params.status) {
        query.set('status', params.status);
    }
    if (params.roleCode) {
        query.set('roleCode', params.roleCode);
    }

    const suffix = query.toString() ? `?${query.toString()}` : '';

    const response = await apiFetch(
        `/api/v1/staff/directory${suffix}`,
        { method: 'GET' }
    );

    const data = await readApiResponse(response);

    // Support both paginated and plain-array responses.
    if (Array.isArray(data)) {
        return {
            content: data.map(normalizeStaffRecord),
            page: 0,
            size: data.length,
            totalElements: data.length,
            totalPages: data.length > 0 ? 1 : 0,
        };
    }

    return {
        ...data,
        content: Array.isArray(data?.content)
            ? data.content.map(normalizeStaffRecord)
            : [],
    };
}
